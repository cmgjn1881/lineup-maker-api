package com.lineupmaker.user.service;

import com.lineupmaker.common.exception.NotFoundException;
import com.lineupmaker.formation.repository.FormationRepository;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.repository.TeamRepository;
import com.lineupmaker.team.service.TeamService;
import com.lineupmaker.user.dto.IdentityResponse;
import com.lineupmaker.user.dto.LinkResponse;
import com.lineupmaker.user.dto.MergeRequest;
import com.lineupmaker.user.dto.MergeRequiredResponse;
import com.lineupmaker.user.dto.MergeRequiredResponse.TeamSummary;
import com.lineupmaker.user.dto.SocialLoginRequest;
import com.lineupmaker.user.entity.UserIdentity;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import com.lineupmaker.user.repository.UserIdentityRepository;
import com.lineupmaker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 계정 연결과 합치기. 팀·라인업은 계정에 붙고, 카카오·구글은 그 계정에 들어가는 로그인 수단이다.
 *
 * <p>연결: 로그인한 계정에 다른 로그인 수단을 붙인다. 그 수단으로 이미 만든 계정이 있으면
 * <ul>
 *   <li>그 계정에 팀이 없으면 그 계정을 지우고 수단만 옮긴다.</li>
 *   <li>팀이 있으면 바로 합치지 않고 409와 두 계정의 팀 목록을 준다. 사용자가 확인하고 남길 팀을 고르면 합친다.</li>
 * </ul>
 * 두 계정 모두 본인 것임은 지금 로그인(Access Token)과 연결하려는 수단의 토큰 검증으로 확인한다.
 * 합치기 단계에서는 토큰을 다시 받지 않고, 연결 단계에서 만든 mergeToken(Redis, 10분)으로 이어간다.
 *
 * <p>외부 호출(토큰 검증)은 트랜잭션 밖에서 하고 DB 작업만 트랜잭션으로 묶는다 (UserService.socialLogin과 같은 이유).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountLinkService {

    static final Duration MERGE_TOKEN_TTL = Duration.ofMinutes(10);
    static final String MERGE_KEY_PREFIX = "accountMerge:";
    static final String MERGE_EXPIRED_MESSAGE = "계정 합치기 요청이 만료되었습니다. 다시 연결해 주세요.";

    private final SocialTokenVerifier socialTokenVerifier;
    private final UserRepository userRepository;
    private final UserIdentityRepository identityRepository;
    private final TeamRepository teamRepository;
    private final FormationRepository formationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final TransactionTemplate transactionTemplate;

    /** 연결 결과. mergeRequired가 있으면 409로 응답한다. */
    public record LinkResult(LinkResponse linked, MergeRequiredResponse mergeRequired) {}

    /** 합치기 단계로 넘길 정보. Redis에 "내 ID 다른 계정 ID provider providerId"로 저장한다. */
    record MergeTicket(UUID userId, UUID otherUserId, String provider, String providerId) {
        String serialize() {
            return String.join(" ", userId.toString(), otherUserId.toString(), provider, providerId);
        }

        static MergeTicket parse(String value) {
            String[] parts = value.split(" ", 4);
            return new MergeTicket(UUID.fromString(parts[0]), UUID.fromString(parts[1]), parts[2], parts[3]);
        }
    }

    private record LinkOutcome(LinkResponse linked, MergeRequiredResponse preview, MergeTicket ticket, UUID removedUserId) {}

    public LinkResult link(UUID userId, SocialLoginRequest request) {
        SocialProfile profile = socialTokenVerifier.verify(request);
        LinkOutcome outcome = transactionTemplate.execute(status -> linkInTransaction(userId, profile));

        if (outcome.removedUserId() != null) {
            // 지운 계정으로는 더 이상 토큰을 갱신할 수 없게 한다
            refreshTokenRepository.deleteById(outcome.removedUserId());
        }
        if (outcome.ticket() == null) {
            return new LinkResult(outcome.linked(), null);
        }
        String mergeToken = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(MERGE_KEY_PREFIX + mergeToken, outcome.ticket().serialize(), MERGE_TOKEN_TTL);
        MergeRequiredResponse p = outcome.preview();
        return new LinkResult(null, new MergeRequiredResponse(p.status(), mergeToken, MERGE_TOKEN_TTL.toSeconds(),
                p.provider(), p.otherEmail(), p.maxTeams(), p.keepCount(), p.myTeams(), p.otherTeams()));
    }

    private LinkOutcome linkInTransaction(UUID userId, SocialProfile profile) {
        Users me = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다: " + userId));
        List<UserIdentity> mine = identityRepository.findLinked(me.getUserId());
        UserIdentity target = identityRepository.findWithUser(profile.provider(), profile.providerId()).orElse(null);

        if (target != null && target.getUser().getUserId().equals(userId)) {
            target.updateEmail(profile.email());
            return new LinkOutcome(linked("ALREADY_LINKED", mine), null, null, null);
        }
        if (hasProvider(mine, profile.provider())) {
            throw new IllegalArgumentException("이미 다른 " + SocialTokenVerifier.label(profile.provider())
                    + " 계정이 연결되어 있습니다.");
        }
        if (target == null) {
            identityRepository.save(new UserIdentity(me, profile.provider(), profile.providerId(), profile.email()));
            return new LinkOutcome(linked("LINKED", identityRepository.findLinked(me.getUserId())), null, null, null);
        }

        Users other = target.getUser();
        checkMergeable(mine, identityRepository.findLinked(other.getUserId()));
        target.updateEmail(profile.email());

        List<Team> otherTeams = teamsOf(other.getUserId());
        if (otherTeams.isEmpty()) {
            // 팀이 없는 계정은 확인 없이 로그인 수단만 옮기고 지운다
            absorb(me, other.getUserId());
            return new LinkOutcome(linked("LINKED", identityRepository.findLinked(me.getUserId())), null, null, other.getUserId());
        }

        List<Team> myTeams = teamsOf(userId);
        int keepCount = Math.min(TeamService.MAX_TEAMS_PER_USER, myTeams.size() + otherTeams.size());
        MergeRequiredResponse preview = new MergeRequiredResponse("MERGE_REQUIRED", null, 0, profile.provider(),
                target.getEmail(), TeamService.MAX_TEAMS_PER_USER, keepCount, summaries(myTeams), summaries(otherTeams));
        return new LinkOutcome(null, preview,
                new MergeTicket(userId, other.getUserId(), profile.provider(), profile.providerId()), null);
    }

    /**
     * 계정 합치기. 고른 팀만 남기고 다른 계정의 팀·로그인 수단을 지금 계정으로 옮긴 뒤 다른 계정을 지운다.
     * 고르지 않은 팀은 선수·라인업과 함께 삭제된다. 되돌릴 수 없다.
     */
    public LinkResponse merge(UUID userId, MergeRequest request) {
        if (request == null || !StringUtils.hasText(request.mergeToken())) {
            throw new IllegalArgumentException("mergeToken을 보내 주세요.");
        }
        String key = MERGE_KEY_PREFIX + request.mergeToken();
        Object stored = redisTemplate.opsForValue().get(key);
        if (!(stored instanceof String value)) {
            throw new IllegalArgumentException(MERGE_EXPIRED_MESSAGE);
        }
        MergeTicket ticket = MergeTicket.parse(value);
        if (!ticket.userId().equals(userId)) {
            // 다른 사람이 만든 mergeToken
            throw new IllegalArgumentException(MERGE_EXPIRED_MESSAGE);
        }

        LinkResponse response = transactionTemplate.execute(status -> mergeInTransaction(ticket, request.keepTeamIds()));

        redisTemplate.delete(key);
        refreshTokenRepository.deleteById(ticket.otherUserId());
        return response;
    }

    private LinkResponse mergeInTransaction(MergeTicket ticket, List<Long> keepTeamIds) {
        Users me = userRepository.findById(ticket.userId())
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다: " + ticket.userId()));
        // 같은 mergeToken으로 동시에 두 번 요청해도 한 번만 합쳐진다. 두 번째는 다른 계정이 이미 없어 실패한다
        Users other = userRepository.findByIdForUpdate(ticket.otherUserId())
                .orElseThrow(() -> new IllegalArgumentException(MERGE_EXPIRED_MESSAGE));

        // 10분 사이에 로그인 수단이 바뀌었을 수 있어 다시 확인한다
        UserIdentity target = identityRepository.findWithUser(ticket.provider(), ticket.providerId())
                .filter(identity -> identity.getUser().getUserId().equals(other.getUserId()))
                .orElseThrow(() -> new IllegalArgumentException(MERGE_EXPIRED_MESSAGE));
        checkMergeable(identityRepository.findLinked(me.getUserId()), identityRepository.findLinked(target.getUser().getUserId()));

        List<Team> myTeams = teamsOf(me.getUserId());
        List<Team> otherTeams = teamsOf(other.getUserId());
        Set<Long> allIds = Stream.concat(myTeams.stream(), otherTeams.stream()).map(Team::getTeamId).collect(Collectors.toSet());
        int keepCount = Math.min(TeamService.MAX_TEAMS_PER_USER, allIds.size());

        Set<Long> keep = keepTeamIds == null ? Set.of() : new HashSet<>(keepTeamIds.stream().filter(Objects::nonNull).toList());
        if (keepTeamIds == null || keep.size() != keepTeamIds.size() || keep.size() != keepCount || !allIds.containsAll(keep)) {
            throw new IllegalArgumentException("남길 팀을 두 계정의 팀 중에서 " + keepCount + "개 골라 주세요.");
        }

        List<Long> removed = allIds.stream().filter(id -> !keep.contains(id)).toList();
        if (!removed.isEmpty()) {
            // 선수·포메이션·배치·심판 정보는 DB의 ON DELETE CASCADE로 함께 삭제된다
            teamRepository.deleteAllByIdInBatch(removed);
        }
        List<Long> moved = otherTeams.stream().map(Team::getTeamId).filter(keep::contains).toList();
        if (!moved.isEmpty()) {
            teamRepository.moveOwner(moved, me);
            formationRepository.moveUserByTeamIds(moved, me);
        }
        absorb(me, other.getUserId());

        log.info("Accounts merged: removed user {}, kept {} team(s), moved {} team(s), deleted {} team(s)",
                other.getUserId(), keep.size(), moved.size(), removed.size());
        return linked("MERGED", identityRepository.findLinked(me.getUserId()));
    }

    /** 다른 계정의 로그인 수단을 모두 옮기고 그 계정을 지운다. 팀은 미리 옮기거나 지워 둔다. */
    private void absorb(Users me, UUID otherUserId) {
        identityRepository.moveAll(otherUserId, me);
        userRepository.deleteAllByIdInBatch(List.of(otherUserId));
    }

    /** 계정마다 카카오·구글은 하나씩만 연결할 수 있다. 두 계정에 같은 종류의 수단이 있으면 합칠 수 없다. */
    private static void checkMergeable(List<UserIdentity> mine, List<UserIdentity> others) {
        for (UserIdentity identity : others) {
            if (hasProvider(mine, identity.getProvider())) {
                throw new IllegalArgumentException("합치려는 계정에 다른 " + SocialTokenVerifier.label(identity.getProvider())
                        + " 계정이 연결되어 있어 합칠 수 없습니다.");
            }
        }
    }

    private static boolean hasProvider(List<UserIdentity> identities, String provider) {
        return identities.stream().anyMatch(identity -> identity.getProvider().equals(provider));
    }

    private List<Team> teamsOf(UUID userId) {
        return teamRepository.findByOwner_UserId(userId, Sort.by("teamId"));
    }

    private static List<TeamSummary> summaries(List<Team> teams) {
        return teams.stream().map(team -> new TeamSummary(team.getTeamId(), team.getName())).toList();
    }

    private static LinkResponse linked(String status, List<UserIdentity> identities) {
        return new LinkResponse(status, identities.stream().map(IdentityResponse::from).toList());
    }
}
