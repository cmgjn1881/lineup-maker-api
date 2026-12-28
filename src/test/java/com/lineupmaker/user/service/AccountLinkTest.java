package com.lineupmaker.user.service;

import com.lineupmaker.user.dto.IdentityResponse;
import com.lineupmaker.user.dto.LoginResponse;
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
import static org.mockito.Mockito.when;

/**
 * 로그인 수단(user_identity)으로 로그인하기.
 * 토큰 검증(카카오·구글 호출)은 가짜로 바꾸고, DB 작업은 실제 JPA로 확인한다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class AccountLinkTest {

    @Autowired private TestEntityManager em;
    @Autowired private UserRepository userRepository;
    @Autowired private UserIdentityRepository identityRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private final SocialTokenVerifier tokenVerifier = mock(SocialTokenVerifier.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    @SuppressWarnings("unchecked")
    private final RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
    private final Map<String, Object> redis = new HashMap<>();

    private UserService userService;

    private static final SocialProfile KAKAO = new SocialProfile("kakao", "k-1", "haram@kakao.com", "송하람");

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // 테스트 트랜잭션 안에서 그대로 실행된다 (REQUIRED)
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        SocialIdentityService identities = new SocialIdentityService(identityRepository, userRepository);
        userService = new UserService(userRepository, null,
                new JwtTokenProvider(Base64.getEncoder().encodeToString(new byte[64]), 3600, 604800),
                refreshTokenRepository, redisTemplate, null, tokenVerifier, identities, identityRepository, tx);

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

    private List<String> providers(UUID userId) {
        return identityRepository.findByUser_UserIdOrderByLinkedAtAscIdentityIdAsc(userId).stream()
                .map(UserIdentity::getProvider).toList();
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
}
