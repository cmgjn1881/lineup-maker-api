package com.lineupmaker.player.service;

import com.lineupmaker.common.exception.NotFoundException;
import com.lineupmaker.common.request.DeleteIds;
import com.lineupmaker.common.request.TextInput;
import com.lineupmaker.formation.repository.FormationPlayerRepository;
import com.lineupmaker.player.dto.PlayerCreateRequest;
import com.lineupmaker.player.dto.PlayerUpdateRequest;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.repository.PlayerRepository;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.repository.TeamRepository;
import com.lineupmaker.team.service.TeamAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerService {

    private static final int MAX_PLAYERS_PER_TEAM = 30;
    // 용병은 정규 선수와 따로 센다
    static final int MAX_GUESTS_PER_TEAM = 10;
    // DB 컬럼 player.name VARCHAR(50), player.position VARCHAR(20)과 같은 길이
    static final int MAX_NAME_LENGTH = 50;
    static final int MAX_POSITION_LENGTH = 20;
    static final String GUEST_BACK_NUMBER_MESSAGE = "용병은 등번호를 입력할 수 없습니다.";
    // DB 제약조건 player_back_number_check와 같은 범위
    static final int MIN_BACK_NUMBER = 1;
    static final int MAX_BACK_NUMBER = 99;

    /**
     * 등번호가 허용 범위(1~99)인지 확인한다. 벗어나면 DB 제약조건 위반(500) 대신 400으로 응답하도록 미리 막는다.
     */
    static void validateBackNumber(Integer backNumber) {
        if (backNumber == null) {
            throw new IllegalArgumentException("등번호를 입력해 주세요.");
        }
        if (backNumber < MIN_BACK_NUMBER || backNumber > MAX_BACK_NUMBER) {
            throw new IllegalArgumentException(
                    "등번호는 " + MIN_BACK_NUMBER + "~" + MAX_BACK_NUMBER + " 사이여야 합니다.");
        }
    }

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final FormationPlayerRepository placementRepository;
    private final TeamAccess teamAccess;

    @Transactional
    public Player createPlayer(Long teamId, PlayerCreateRequest request, UUID ownerId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 팀 ID입니다: " + teamId));

        if (!teamAccess.canEdit(team, ownerId)) {
            throw new AccessDeniedException("이 팀에 선수를 추가할 권한이 없습니다. (팀 소유자만 가능)");
        }

        TextInput.require(request.getName(), "선수 이름", MAX_NAME_LENGTH);
        TextInput.require(request.getPosition(), "포지션", MAX_POSITION_LENGTH);

        boolean guest = Boolean.TRUE.equals(request.getGuest());
        if (guest) {
            validateGuestCapacity(teamId, request);
            return playerRepository.save(Player.builder()
                    .team(team)
                    .name(request.getName())
                    .position(request.getPosition())
                    .guest(true)
                    .build());
        }

        validateBackNumber(request.getBackNumber());

        long currentPlayerCount = playerRepository.countByTeamTeamIdAndGuest(teamId, false);
        if (currentPlayerCount >= MAX_PLAYERS_PER_TEAM) {
            throw new IllegalStateException("선수는 팀당 최대 " + MAX_PLAYERS_PER_TEAM + "명까지 생성할 수 있습니다.");
        }

        playerRepository.findByTeamAndBackNumber(team, request.getBackNumber())
                .ifPresent(p -> {
                    throw new IllegalArgumentException("이미 사용중인 등번호입니다.");
                });

        Player newPlayer = Player.builder()
                .team(team)
                .name(request.getName())
                .position(request.getPosition())
                .backNumber(request.getBackNumber())
                .build();

        return playerRepository.save(newPlayer);
    }

    /** 용병 추가 조건: 등번호 없이, 팀당 최대 10명. */
    private void validateGuestCapacity(Long teamId, PlayerCreateRequest request) {
        if (request.getBackNumber() != null) {
            throw new IllegalArgumentException(GUEST_BACK_NUMBER_MESSAGE);
        }
        long currentGuestCount = playerRepository.countByTeamTeamIdAndGuest(teamId, true);
        if (currentGuestCount >= MAX_GUESTS_PER_TEAM) {
            throw new IllegalStateException("용병은 팀당 최대 " + MAX_GUESTS_PER_TEAM + "명까지 추가할 수 있습니다.");
        }
    }

    @Transactional
    public Player updatePlayer(Long playerId, PlayerUpdateRequest request, UUID ownerId) {

        Player player = playerRepository.findByIdWithTeam(playerId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 선수 ID입니다: " + playerId));

        if (!teamAccess.canEdit(player.getTeam(), ownerId)) {
            throw new AccessDeniedException("이 선수를 수정할 권한이 없습니다. (팀 소유자만 가능)");
        }

        TextInput.requireIfPresent(request.getName(), "선수 이름", MAX_NAME_LENGTH);
        TextInput.requireIfPresent(request.getPosition(), "포지션", MAX_POSITION_LENGTH);

        // 용병은 이름·포지션만 수정한다 (정규 선수로 바꾸는 기능은 아직 없다)
        if (player.isGuest()) {
            if (request.getBackNumber() != null) {
                throw new IllegalArgumentException(GUEST_BACK_NUMBER_MESSAGE);
            }
            player.updateDetails(request.getName(), request.getPosition(), null);
            return player;
        }

        // 등번호를 보내지 않았거나(부분 수정) 그대로면 중복 검사 없이 나머지만 수정한다
        if (request.getBackNumber() == null || player.getBackNumber().equals(request.getBackNumber())) {
            player.updateDetails(request.getName(), request.getPosition(), request.getBackNumber());
            return player;
        }

        validateBackNumber(request.getBackNumber());

        Team team = player.getTeam();
        playerRepository.findByTeamAndBackNumber(team, request.getBackNumber())
                .ifPresent(p -> {
                    throw new IllegalArgumentException("이미 사용중인 등번호입니다.");
                });

        player.updateDetails(request.getName(), request.getPosition(), request.getBackNumber());

        return player;
    }

    /** 단건 삭제 (구버전 앱 호환용). 일괄 삭제와 같은 규칙으로 처리한다. */
    @Transactional
    public void deletePlayer(Long teamId, Long playerId, UUID ownerId) {
        deletePlayers(teamId, List.of(playerId), ownerId);
    }

    /**
     * 팀의 선수를 하나 또는 여러 명 삭제한다.
     * 하나라도 없거나, 이 팀 소속이 아니거나, 편집 권한(TeamAccess.canEdit, 지금은 팀 주인)이 없으면 아무것도 지우지 않고 예외를 던진다.
     * 포메이션에 배치된 기록도 같은 트랜잭션에서 DELETE 한 번으로 함께 지운다.
     */
    @Transactional
    public void deletePlayers(Long teamId, List<Long> playerIds, UUID ownerId) {
        Set<Long> ids = DeleteIds.normalize(playerIds);

        List<Long> ownedIds = playerRepository.findIdsInTeamOwnedBy(ids, teamId, ownerId);
        if (ownedIds.size() != ids.size()) {
            throw new IllegalArgumentException("존재하지 않거나 삭제할 권한이 없는 선수가 있습니다: "
                    + DeleteIds.missing(ids, ownedIds));
        }

        placementRepository.deleteByPlayerIds(ids);
        playerRepository.deleteAllByIdInBatch(ids);
    }

    /**
     * 팀의 선수 목록. 팀 주인만 조회할 수 있다.
     * 없는 팀은 404(NotFoundException), 남의 팀은 403(AccessDeniedException)으로 응답한다.
     */
    public List<Player> getPlayersByTeamId(Long teamId, UUID ownerId) {
        Team team = teamRepository.findByIdWithUser(teamId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 팀 ID입니다: " + teamId));
        if (!teamAccess.canView(team, ownerId)) {
            throw new AccessDeniedException("이 팀의 선수를 조회할 권한이 없습니다. (팀 소유자만 가능)");
        }
        return playerRepository.findByTeamTeamIdWithTeam(teamId);
    }
}
