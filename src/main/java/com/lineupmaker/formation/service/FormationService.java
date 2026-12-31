package com.lineupmaker.formation.service;

import com.lineupmaker.common.exception.NotFoundException;
import com.lineupmaker.common.request.LegacySort;
import com.lineupmaker.common.request.DeleteIds;
import com.lineupmaker.common.request.TextInput;
import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.dto.FormationPlayerResponse;
import com.lineupmaker.formation.dto.FormationResponse;
import com.lineupmaker.formation.dto.FormationThumbnailPoint;
import com.lineupmaker.formation.dto.FormationUpcomingResponse;
import com.lineupmaker.formation.dto.PlayerPlacementDto;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.entity.FormationPlayer;
import com.lineupmaker.formation.entity.FormationQuarterReferee;
import com.lineupmaker.formation.repository.FormationPlayerRepository;
import com.lineupmaker.formation.repository.FormationQuarterCountRow;
import com.lineupmaker.formation.repository.FormationQuarterRefereeRepository;
import com.lineupmaker.formation.repository.FormationRepository;
import com.lineupmaker.formation.repository.FormationThumbnailRow;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.repository.PlayerRepository;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.repository.TeamRepository;
import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FormationService {

    // 2026-12: 32 → 100으로 늘림 (매주 1경기 기준 약 2년 치).
    // 팀 2개 × 100개 × 사용자 100명이 모두 채워도 약 200MB로 Supabase 무료 플랜(500MB) 안에 들어간다.
    private static final int MAX_FORMATIONS_PER_TEAM = 100;
    // DB 컬럼 formation_quarter_referee.referee_name VARCHAR(50)과 같은 길이
    static final int MAX_REFEREE_NAME_LENGTH = 50;
    // DB 컬럼 formation.name, match_place, opponent VARCHAR(100)과 같은 길이
    static final int MAX_TEXT_LENGTH = 100;
    static final int MAX_PAGE_SIZE = 50;
    // 같은 수정 시각이 있어도 페이지 사이에 항목이 겹치거나 빠지지 않도록 formationId로 한 번 더 정렬한다
    static final Sort UPDATED_AT_ORDER = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("formationId"));

    /** 포메이션 이름·경기 장소·상대 팀 길이 검사. 생성 시에는 이름이 반드시 있어야 한다. */
    static void validateTexts(FormationCreateRequest request, boolean creating) {
        if (creating) {
            TextInput.require(request.getName(), "포메이션 이름", MAX_TEXT_LENGTH);
        } else {
            TextInput.requireIfPresent(request.getName(), "포메이션 이름", MAX_TEXT_LENGTH);
        }
        TextInput.checkLength(request.getMatchPlace(), "경기 장소", MAX_TEXT_LENGTH);
        TextInput.checkLength(request.getOpponent(), "상대 팀", MAX_TEXT_LENGTH);
    }

    /**
     * 심판 이름이 DB 컬럼 길이(50자)를 넘지 않는지 확인한다. 넘으면 DB 오류(500) 대신 400으로 응답하도록 미리 막는다.
     * 길이는 PostgreSQL VARCHAR처럼 글자(코드 포인트) 수로 센다. 빈 이름은 저장하지 않으므로 검사하지 않는다.
     */
    static void validateReferees(Map<Integer, String> referees) {
        if (referees == null) {
            return;
        }
        referees.forEach((quarter, refereeName) -> {
            if (StringUtils.hasText(refereeName)
                    && refereeName.codePointCount(0, refereeName.length()) > MAX_REFEREE_NAME_LENGTH) {
                throw new IllegalArgumentException(
                        quarter + "쿼터 심판 이름은 " + MAX_REFEREE_NAME_LENGTH + "자 이하여야 합니다.");
            }
        });
    }

    private final FormationRepository formationRepository;
    private final FormationPlayerRepository placementRepository;
    private final FormationQuarterRefereeRepository quarterRefereeRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final TeamAccess teamAccess;

    @Transactional
    public Formation createFormation(FormationCreateRequest request, UUID currentUserId) {
        validateTexts(request, true);
        validateReferees(request.getReferees());

        Team team = teamRepository.findById(request.getTeamId())
                .orElseThrow(() -> new NotFoundException("존재하지 않는 팀 ID입니다."));

        if (!teamAccess.canEdit(team, currentUserId)) {
            throw new AccessDeniedException("이 팀에 대한 포메이션을 생성할 권한이 없습니다.");
        }
        // 편집 권한이 있으면 사용자가 존재하므로 조회 없이 참조만 쓴다 (작성자 FK에만 쓰인다)
        Users user = userRepository.getReferenceById(currentUserId);

        long currentFormationCount = formationRepository.countByTeamTeamId(request.getTeamId());
        if (currentFormationCount >= MAX_FORMATIONS_PER_TEAM) {
            throw new IllegalStateException("포메이션은 팀당 최대 " + MAX_FORMATIONS_PER_TEAM + "개까지 생성할 수 있습니다.");
        }

        Formation formation = Formation.builder()
                .user(user)
                .team(team)
                .name(request.getName())
                .build();
        formation.updateMatchInfo(request.getMatchAt(), request.getMatchPlace(), request.getOpponent(), false);
        formation = formationRepository.save(formation);

        // 선수 배치 정보 저장
        savePlacements(formation, request.getTeamId(), request.getPlacements());

        // 심판 정보 저장
        saveQuarterReferees(formation, request.getReferees());

        return formation;
    }

    public FormationResponse getFormationDetails(Long formationId, UUID currentUserId) {
        Formation formation = formationRepository.findByIdWithUserAndTeam(formationId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 포메이션 ID입니다: " + formationId));

        if (!teamAccess.canView(formation.getTeam(), currentUserId)) {
            throw new AccessDeniedException("이 포메이션을 조회할 권한이 없습니다.");
        }

        List<FormationPlayer> placements = placementRepository.findAllWithPlayerByFormationId(formationId);

        List<FormationPlayerResponse> placementResponses = placements.stream()
                .map(FormationPlayerResponse::new)
                .toList();

        // 심판 정보(quarterReferees)는 LAZY지만 트랜잭션 안에서 DTO를 만들므로 이때 읽힌다
        return new FormationResponse(formation, placementResponses);
    }

    @Transactional
    public Formation updateFormation(Long formationId, FormationCreateRequest request, UUID currentUserId) {
        // 기존 배치·심판 정보를 지우기 전에 검사한다
        validateTexts(request, false);
        validateReferees(request.getReferees());
        Formation existingFormation = formationRepository.findByIdWithUserAndTeam(formationId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 포메이션 ID입니다: " + formationId));

        if (!teamAccess.canEdit(existingFormation.getTeam(), currentUserId)) {
            throw new AccessDeniedException("이 포메이션을 수정할 권한이 없습니다.");
        }

        // 기존 정보 삭제 (선수 배치 및 심판 정보). 조회 없이 DELETE 한 번씩만 실행한다.
        // 벌크 DELETE는 바로 실행되므로, 아래에서 새로 저장하는 행과 유니크 제약이 겹치지 않는다.
        placementRepository.deleteByFormationId(formationId);
        quarterRefereeRepository.deleteByFormationId(formationId);

        existingFormation.touch();
        existingFormation.updateName(request.getName());
        existingFormation.updateMatchInfo(
                request.getMatchAt(),
                request.getMatchPlace(),
                request.getOpponent(),
                Boolean.TRUE.equals(request.getClearMatch()));

        // 새로운 정보 저장 (선수 배치)
        savePlacements(existingFormation, existingFormation.getTeam().getTeamId(), request.getPlacements());

        // 새로운 정보 저장 (심판)
        saveQuarterReferees(existingFormation, request.getReferees());

        return existingFormation;
    }

    public List<Formation> getFormationsByOwner(UUID userId, Long teamId, String sort) {
        return formationRepository.findByUser_UserIdAndTeam_TeamId(userId, teamId, LegacySort.of(sort));
    }

    /**
     * 포메이션 목록을 페이지 단위로 조회한다 (무한 스크롤용).
     * 정렬: updatedAt(기본, 최근 수정순) / matchAt(다가오는 경기 가까운 순 → 지난 경기 최근 순 → 경기 날짜 없음).
     * 같은 값이 있어도 페이지 사이에 항목이 겹치거나 빠지지 않도록 formationId로 한 번 더 정렬한다.
     */
    public Page<Formation> getFormationPage(UUID userId, Long teamId, String sort, int page, int size) {
        return getFormationPage(userId, teamId, sort, page, size, Instant.now());
    }

    Page<Formation> getFormationPage(UUID userId, Long teamId, String sort, int page, int size, Instant now) {
        if (page < 0) {
            throw new IllegalArgumentException("page는 0 이상이어야 합니다.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size는 1~" + MAX_PAGE_SIZE + " 사이여야 합니다.");
        }
        if ("matchAt".equalsIgnoreCase(sort)) {
            return formationRepository.findPageOrderByMatchAt(userId, teamId, now, PageRequest.of(page, size));
        }
        // 예전에 쓰던 createdAt·name이나 모르는 값이 와도 오류 없이 기본 순서로 준다 (웹·구버전 앱 호환)
        return formationRepository.findByUser_UserIdAndTeam_TeamId(
                userId, teamId, PageRequest.of(page, size, UPDATED_AT_ORDER));
    }

    /**
     * 로그인한 사용자의 모든 팀에서 가장 가까운 경기 하나. 없으면 빈 값.
     * 경기 일시가 현재 시각 이후인 경기 중 가장 빠른 것이다. 곧 시작하는 경기도 나오고, 시작 시각이 지나면 다음 경기가 나온다.
     * 목록의 경기 날짜순(sort=matchAt)에서 "다가오는 경기"를 나누는 기준과 같다.
     * 바꾸면 Swagger 설명(FormationController#getUpcomingFormation)도 함께 고친다.
     */
    public Optional<Formation> getUpcomingFormation(UUID ownerId) {
        return getUpcomingFormation(ownerId, Instant.now());
    }

    Optional<Formation> getUpcomingFormation(UUID ownerId, Instant now) {
        return formationRepository.findUpcoming(ownerId, now, PageRequest.of(0, 1))
                .stream().findFirst();
    }

    /** 홈의 "다가오는 경기" 카드. 경기 조회와 썸네일·작성 쿼터 수를 한 트랜잭션에서 읽는다. */
    public Optional<FormationUpcomingResponse> getUpcomingResponse(UUID ownerId) {
        return getUpcomingFormation(ownerId).map(formation -> {
            List<Formation> one = List.of(formation);
            return new FormationUpcomingResponse(
                    formation,
                    getFirstQuarterThumbnails(one).getOrDefault(formation.getFormationId(), List.of()),
                    getFilledQuarterCounts(one).getOrDefault(formation.getFormationId(), 0));
        });
    }

    /**
     * 포메이션 목록 썸네일용 1쿼터 좌표를 포메이션 ID별로 묶어 반환합니다. 쿼리는 한 번만 실행됩니다.
     */
    public Map<Long, List<FormationThumbnailPoint>> getFirstQuarterThumbnails(List<Formation> formations) {
        if (formations.isEmpty()) {
            return Map.of();
        }
        List<Long> formationIds = formations.stream().map(Formation::getFormationId).toList();
        return placementRepository.findFirstQuarterPointsByFormationIds(formationIds).stream()
                .collect(Collectors.groupingBy(
                        FormationThumbnailRow::getFormationId,
                        Collectors.mapping(
                                row -> new FormationThumbnailPoint(
                                        row.getCoordX(), row.getCoordY(), row.getBackNumber(), row.getPosition(),
                                        row.getGuest()),
                                Collectors.toList())));
    }

    /**
     * 포메이션 목록의 "N/4쿼터 작성" 표시용으로, 포메이션 ID별 배치된 쿼터 수를 반환합니다. 쿼리는 한 번만 실행됩니다.
     * 배치가 없는 포메이션은 맵에 없으므로 호출하는 쪽에서 0으로 처리합니다.
     */
    public Map<Long, Integer> getFilledQuarterCounts(List<Formation> formations) {
        if (formations.isEmpty()) {
            return Map.of();
        }
        List<Long> formationIds = formations.stream().map(Formation::getFormationId).toList();
        return placementRepository.countFilledQuartersByFormationIds(formationIds).stream()
                .collect(Collectors.toMap(
                        FormationQuarterCountRow::getFormationId,
                        row -> row.getFilledQuarters().intValue()));
    }

    /** 단건 삭제 (구버전 앱 호환용). 일괄 삭제와 같은 규칙으로 처리한다. */
    @Transactional
    public void deleteFormation(Long formationId, UUID currentUserId) {
        deleteFormations(List.of(formationId), currentUserId);
    }

    /**
     * 포메이션을 하나 또는 여러 개 삭제한다.
     * 하나라도 없거나 편집 권한(TeamAccess.canEdit, 지금은 팀 주인)이 없는 팀의 포메이션이면 아무것도 지우지 않고 예외를 던진다.
     * 배치·심판 정보도 같은 트랜잭션에서 DELETE 한 번씩으로 함께 지운다. 운영 DB에는 ON DELETE CASCADE가 있지만
     * 이에 기대지 않고 직접 지워, DB 설정과 상관없이 같은 결과가 나오게 한다.
     */
    @Transactional
    public void deleteFormations(List<Long> formationIds, UUID currentUserId) {
        Set<Long> ids = DeleteIds.normalize(formationIds);

        List<Long> ownedIds = formationRepository.findIdsOwnedBy(ids, currentUserId);
        if (ownedIds.size() != ids.size()) {
            throw new IllegalArgumentException("존재하지 않거나 삭제할 권한이 없는 포메이션이 있습니다: "
                    + DeleteIds.missing(ids, ownedIds));
        }

        placementRepository.deleteByFormationIds(ids);
        quarterRefereeRepository.deleteByFormationIds(ids);
        formationRepository.deleteAllByIdInBatch(ids);
    }

    /**
     * 선수 배치를 저장한다. 배치마다 선수를 따로 조회하지 않고, 필요한 선수를 한 번의 쿼리로 가져온다.
     * 없는 선수 ID나 다른 팀 선수가 있으면 예외를 던진다 (트랜잭션 전체가 롤백된다).
     */
    private void savePlacements(Formation formation, Long teamId, List<PlayerPlacementDto> placementDtos) {
        if (placementDtos == null || placementDtos.isEmpty()) {
            return;
        }

        Set<Long> playerIds = new HashSet<>();
        // 같은 쿼터에 같은 선수를 두 번 넣으면 DB 유니크 제약(formation_id, player_id, quarter)에 걸려 500이 나므로 먼저 막는다
        Set<String> playerQuarters = new HashSet<>();
        for (PlayerPlacementDto dto : placementDtos) {
            if (dto.getPlayerId() == null) {
                throw new IllegalArgumentException("선수 ID가 없는 배치가 있습니다.");
            }
            if (dto.getQuarter() == null || dto.getCoordX() == null || dto.getCoordY() == null) {
                throw new IllegalArgumentException("배치에는 쿼터와 좌표(coordX, coordY)가 모두 있어야 합니다.");
            }
            if (!playerQuarters.add(dto.getPlayerId() + ":" + dto.getQuarter())) {
                throw new IllegalArgumentException(
                        "같은 쿼터에 같은 선수를 두 번 배치할 수 없습니다: " + dto.getQuarter() + "쿼터, 선수 ID " + dto.getPlayerId());
            }
            playerIds.add(dto.getPlayerId());
        }
        Map<Long, Player> playersById = playerRepository.findAllById(playerIds).stream()
                .collect(Collectors.toMap(Player::getPlayerId, Function.identity()));

        List<FormationPlayer> placements = new ArrayList<>(placementDtos.size());
        for (PlayerPlacementDto dto : placementDtos) {
            Player player = playersById.get(dto.getPlayerId());
            if (player == null) {
                throw new IllegalArgumentException("존재하지 않는 선수 ID입니다: " + dto.getPlayerId());
            }
            if (!player.getTeam().getTeamId().equals(teamId)) {
                throw new IllegalArgumentException("선수가 해당 팀 소속이 아닙니다.");
            }
            placements.add(FormationPlayer.builder()
                    .formation(formation)
                    .player(player)
                    .quarter(dto.getQuarter())
                    .coordX(dto.getCoordX())
                    .coordY(dto.getCoordY())
                    .build());
        }
        placementRepository.saveAll(placements);
    }

    /** 쿼터별 심판 이름을 저장한다. 이름이 비어 있는 쿼터는 저장하지 않는다. */
    private void saveQuarterReferees(Formation formation, Map<Integer, String> referees) {
        if (referees == null || referees.isEmpty()) {
            return;
        }
        List<FormationQuarterReferee> rows = new ArrayList<>(referees.size());
        referees.forEach((quarter, refereeName) -> {
            if (StringUtils.hasText(refereeName)) {
                rows.add(FormationQuarterReferee.builder()
                        .formation(formation)
                        .quarter(quarter)
                        .refereeName(refereeName)
                        .build());
            }
        });
        quarterRefereeRepository.saveAll(rows);
    }
}
