package com.lineupmaker.user.service;

import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.repository.FormationRepository;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.repository.TeamRepository;
import com.lineupmaker.user.dto.IdentityResponse;
import com.lineupmaker.user.dto.LinkResponse;
import com.lineupmaker.user.dto.LoginResponse;
import com.lineupmaker.user.dto.MergeRequest;
import com.lineupmaker.user.dto.MergeRequiredResponse;
import com.lineupmaker.user.dto.SocialLoginRequest;
import com.lineupmaker.user.entity.UserIdentity;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.jwt.JwtTokenProvider;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import com.lineupmaker.user.repository.UserIdentityRepository;
import com.lineupmaker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 로그인 수단(user_identity)으로 로그인하기, 계정 연결, 계정 합치기.
 * 토큰 검증(카카오·구글 호출)은 가짜로 바꾸고, DB 작업은 실제 JPA로 확인한다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class AccountLinkTest {

    @Autowired private TestEntityManager em;
    @Autowired private UserRepository userRepository;
    @Autowired private UserIdentityRepository identityRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private FormationRepository formationRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private final SocialTokenVerifier tokenVerifier = mock(SocialTokenVerifier.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    @SuppressWarnings("unchecked")
    private final RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
    private final Map<String, Object> redis = new HashMap<>();

    private UserService userService;
    private AccountLinkService linkService;

    private static final SocialProfile KAKAO = new SocialProfile("kakao", "k-1", "haram@kakao.com", "송하람");
    private static final SocialProfile GOOGLE = new SocialProfile("google", "g-1", "haram@gmail.com", "Haram Song");

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // 테스트 트랜잭션 안에서 그대로 실행된다 (REQUIRED)
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        SocialIdentityService identities = new SocialIdentityService(identityRepository, userRepository);
        userService = new UserService(userRepository, null,
                new JwtTokenProvider(Base64.getEncoder().encodeToString(new byte[64]), 3600, 604800),
                refreshTokenRepository, redisTemplate, null, tokenVerifier, identities, identityRepository, tx);
        linkService = new AccountLinkService(tokenVerifier, identities, userRepository, identityRepository,
                teamRepository, formationRepository, refreshTokenRepository, redisTemplate, tx);

        ValueOperations<String, Object> ops = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        doAnswer(inv -> redis.put(inv.getArgument(0), inv.getArgument(1))).when(ops).set(anyString(), any(), any(Duration.class));
        when(ops.get(anyString())).thenAnswer(inv -> redis.get((String) inv.getArgument(0)));
        when(redisTemplate.delete(anyString())).thenAnswer(inv -> redis.remove((String) inv.getArgument(0)) != null);
    }

    private static SocialLoginRequest request(SocialProfile profile) {
        return new SocialLoginRequest(profile.provider(), "token-" + profile.providerId(), null);
    }

    private LoginResponse login(SocialProfile profile) {
        when(tokenVerifier.verify(org.mockito.ArgumentMatchers.argThat(r -> r != null && r.getAccessToken().equals("token-" + profile.providerId()))))
                .thenReturn(profile);
        LoginResponse response = userService.socialLogin(request(profile));
        em.flush();
        em.clear();
        return response;
    }

    private AccountLinkService.LinkResult link(UUID userId, SocialProfile profile) {
        when(tokenVerifier.verify(org.mockito.ArgumentMatchers.argThat(r -> r != null && r.getAccessToken().equals("token-" + profile.providerId()))))
                .thenReturn(profile);
        AccountLinkService.LinkResult result = linkService.link(userId, request(profile));
        em.flush();
        em.clear();
        return result;
    }

    private Team team(UUID ownerId, String name) {
        return em.persist(Team.builder().owner(em.find(Users.class, ownerId)).name(name).build());
    }

    private Formation formation(UUID userId, Team team, String name) {
        return em.persist(Formation.builder().user(em.find(Users.class, userId)).team(team).name(name).build());
    }

    private List<String> providers(UUID userId) {
        return identityRepository.findByUser_UserIdOrderByLinkedAtAscIdentityIdAsc(userId).stream()
                .map(UserIdentity::getProvider).toList();
    }

    private List<String> teamNames(UUID userId) {
        return teamRepository.findByOwner_UserId(userId, org.springframework.data.domain.Sort.by("teamId")).stream()
                .map(Team::getName).toList();
    }

    // --- 로그인

    @Test
    void firstLoginCreatesAccountWithIdentity() {
        UUID id = login(KAKAO).getUserId();

        assertThat(providers(id)).containsExactly("kakao");
        assertThat(userService.getInfo(id).getIdentities())
                .extracting(IdentityResponse::provider, IdentityResponse::email)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("kakao", "haram@kakao.com"));
    }

    @Test
    void singleIdentityAccountTakesLatestNameOnLogin() {
        UUID id = login(KAKAO).getUserId();
        login(new SocialProfile("kakao", "k-1", "new@kakao.com", "새 이름"));

        Users user = userRepository.findById(id).orElseThrow();
        assertThat(user.getUsername()).isEqualTo("새 이름");
        assertThat(user.getEmail()).isEqualTo("new@kakao.com");
    }

    @Test
    void userCreatedBeforeIdentityTableLogsIntoSameAccount() {
        // 마이그레이션 뒤 이전 코드로 가입해 user_identity에 행이 없는 사용자
        Users legacy = userRepository.saveAndFlush(Users.builder().userId(UUID.randomUUID()).username("옛 사용자")
                .provider("kakao").providerId("k-1").isVerified(true).build());
        em.clear();
        assertThat(userService.getInfo(legacy.getUserId()).getIdentities()).extracting(IdentityResponse::provider)
                .containsExactly("kakao");

        assertThat(login(KAKAO).getUserId()).isEqualTo(legacy.getUserId());
        assertThat(providers(legacy.getUserId())).containsExactly("kakao");
    }

    // --- 연결

    @Test
    void linkingNewProviderLetsBothLogIntoSameAccount() {
        UUID id = login(KAKAO).getUserId();

        AccountLinkService.LinkResult result = link(id, GOOGLE);

        assertThat(result.mergeRequired()).isNull();
        assertThat(result.linked().status()).isEqualTo("LINKED");
        assertThat(result.linked().identities()).extracting(IdentityResponse::provider).containsExactly("kakao", "google");
        assertThat(login(GOOGLE).getUserId()).isEqualTo(id);
        // 수단이 둘이면 로그인한 쪽의 이름으로 바뀌지 않는다
        assertThat(userRepository.findById(id).orElseThrow().getUsername()).isEqualTo("송하람");
    }

    @Test
    void linkingAgainIsAlreadyLinked() {
        UUID id = login(KAKAO).getUserId();
        link(id, GOOGLE);

        assertThat(link(id, GOOGLE).linked().status()).isEqualTo("ALREADY_LINKED");
        assertThat(link(id, KAKAO).linked().status()).isEqualTo("ALREADY_LINKED");
    }

    @Test
    void cannotLinkSecondAccountOfSameProvider() {
        UUID id = login(KAKAO).getUserId();
        link(id, GOOGLE);

        assertThatThrownBy(() -> link(id, new SocialProfile("google", "g-2", "other@gmail.com", "다른 사람")))
                .hasMessage("이미 다른 구글 계정이 연결되어 있습니다.");
        assertThat(providers(id)).containsExactly("kakao", "google");
    }

    @Test
    void otherAccountWithoutTeamsIsAbsorbed() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();

        AccountLinkService.LinkResult result = link(me, GOOGLE);

        assertThat(result.linked().status()).isEqualTo("LINKED");
        assertThat(userRepository.findById(other)).isEmpty();
        assertThat(providers(me)).containsExactly("kakao", "google");
        verify(refreshTokenRepository).deleteById(other);
    }

    @Test
    void otherAccountWithTeamsNeedsMerge() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        Team mine = team(me, "FC 새벽");
        Team theirs = team(other, "주말 풋살");

        MergeRequiredResponse merge = link(me, GOOGLE).mergeRequired();

        assertThat(merge.status()).isEqualTo("MERGE_REQUIRED");
        assertThat(merge.mergeToken()).isNotBlank();
        assertThat(merge.otherEmail()).isEqualTo("haram@gmail.com");
        assertThat(merge.keepCount()).isEqualTo(2);
        assertThat(merge.myTeams()).containsExactly(new MergeRequiredResponse.TeamSummary(mine.getTeamId(), "FC 새벽"));
        assertThat(merge.otherTeams()).containsExactly(new MergeRequiredResponse.TeamSummary(theirs.getTeamId(), "주말 풋살"));
        // 확인 전에는 아무것도 바뀌지 않는다
        assertThat(userRepository.findById(other)).isPresent();
        assertThat(providers(me)).containsExactly("kakao");
    }

    // --- 합치기

    @Test
    void mergeMovesTeamsLineupsAndIdentities() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        Team mine = team(me, "FC 새벽");
        Team theirs = team(other, "주말 풋살");
        Formation lineup = formation(other, theirs, "3월 경기");
        String token = link(me, GOOGLE).mergeRequired().mergeToken();

        LinkResponse result = linkService.merge(me, new MergeRequest(token, List.of(mine.getTeamId(), theirs.getTeamId())));
        em.flush();
        em.clear();

        assertThat(result.status()).isEqualTo("MERGED");
        assertThat(result.identities()).extracting(IdentityResponse::provider).containsExactly("kakao", "google");
        assertThat(teamNames(me)).containsExactly("FC 새벽", "주말 풋살");
        assertThat(formationRepository.findById(lineup.getFormationId()).orElseThrow().getUser().getUserId()).isEqualTo(me);
        assertThat(userRepository.findById(other)).isEmpty();
        assertThat(login(GOOGLE).getUserId()).isEqualTo(me);
        assertThat(redis).isEmpty();
        verify(refreshTokenRepository).deleteById(other);
    }

    @Test
    void mergeKeepsOnlyChosenTeamsWhenOverLimit() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        Team keepMine = team(me, "FC 새벽");
        Team dropMine = team(me, "안 쓰는 팀");
        Team keepTheirs = team(other, "주말 풋살");
        MergeRequiredResponse preview = link(me, GOOGLE).mergeRequired();
        assertThat(preview.keepCount()).isEqualTo(2);

        linkService.merge(me, new MergeRequest(preview.mergeToken(), List.of(keepMine.getTeamId(), keepTheirs.getTeamId())));
        em.flush();
        em.clear();

        assertThat(teamNames(me)).containsExactly("FC 새벽", "주말 풋살");
        assertThat(teamRepository.findById(dropMine.getTeamId())).isEmpty();
    }

    @Test
    void invalidTeamChoiceChangesNothing() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        Team a = team(me, "A");
        Team b = team(me, "B");
        Team c = team(other, "C");
        Team stranger = team(login(new SocialProfile("kakao", "k-9", null, "남")).getUserId(), "남의 팀");
        String token = link(me, GOOGLE).mergeRequired().mergeToken();

        for (List<Long> keep : List.of(List.of(a.getTeamId()),                                         // 개수 부족
                List.of(a.getTeamId(), b.getTeamId(), c.getTeamId()),                                  // 개수 초과
                List.of(a.getTeamId(), a.getTeamId()),                                                 // 중복
                List.of(a.getTeamId(), stranger.getTeamId()))) {                                       // 남의 팀
            assertThatThrownBy(() -> linkService.merge(me, new MergeRequest(token, keep)))
                    .hasMessage("남길 팀을 두 계정의 팀 중에서 2개 골라 주세요.");
        }
        em.clear();
        assertThat(teamNames(me)).containsExactly("A", "B");
        assertThat(teamNames(other)).containsExactly("C");
        assertThat(redis).hasSize(1); // 다시 고를 수 있다
    }

    @Test
    void mergeTokenWorksOnlyForItsOwnerAndOnce() {
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        Team a = team(me, "A");
        Team c = team(other, "C");
        String token = link(me, GOOGLE).mergeRequired().mergeToken();
        UUID stranger = login(new SocialProfile("kakao", "k-9", null, "남")).getUserId();

        assertThatThrownBy(() -> linkService.merge(stranger, new MergeRequest(token, List.of(a.getTeamId(), c.getTeamId()))))
                .hasMessage(AccountLinkService.MERGE_EXPIRED_MESSAGE);
        assertThatThrownBy(() -> linkService.merge(me, new MergeRequest("unknown", List.of(a.getTeamId(), c.getTeamId()))))
                .hasMessage(AccountLinkService.MERGE_EXPIRED_MESSAGE);

        linkService.merge(me, new MergeRequest(token, List.of(a.getTeamId(), c.getTeamId())));
        em.flush();
        em.clear();
        assertThatThrownBy(() -> linkService.merge(me, new MergeRequest(token, List.of(a.getTeamId(), c.getTeamId()))))
                .hasMessage(AccountLinkService.MERGE_EXPIRED_MESSAGE);
    }

    @Test
    void cannotMergeAccountsThatBothHaveSameProvider() {
        // 내 계정: 카카오 k-1, 다른 계정: 구글 g-1 + 카카오 k-2 → 카카오가 둘이 되므로 합칠 수 없다
        UUID me = login(KAKAO).getUserId();
        UUID other = login(GOOGLE).getUserId();
        link(other, new SocialProfile("kakao", "k-2", null, "다른 카카오"));
        team(other, "C");

        assertThatThrownBy(() -> link(me, GOOGLE))
                .hasMessage("합치려는 계정에 다른 카카오 계정이 연결되어 있어 합칠 수 없습니다.");
        assertThat(providers(me)).containsExactly("kakao");
    }

    // --- 탈퇴

    @Test
    void withdrawalUnlinksKakaoEvenWhenLinkedAccountUsesGoogle() {
        UUID me = login(GOOGLE).getUserId();
        assertThat(userService.prepareWithdrawal(me, null)).isNull();

        link(me, KAKAO);
        assertThat(userService.prepareWithdrawal(me, null)).isEqualTo("k-1");
    }
}
