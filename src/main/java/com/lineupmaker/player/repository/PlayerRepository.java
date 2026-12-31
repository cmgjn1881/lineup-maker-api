package com.lineupmaker.player.repository;

import com.lineupmaker.player.entity.Player;
import com.lineupmaker.team.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    /**
     * 선수 목록 조회용: 팀 주인이 이 사용자일 때만 팀의 선수를 돌려준다 (TeamAccess.canView와 같은 조건).
     * 권한 확인과 선수 조회를 쿼리 한 번으로 한다. 비어 있으면 없는 팀·남의 팀·선수 없는 팀 중 무엇인지 서비스가 따로 확인한다.
     */
    @Query("SELECT p FROM Player p JOIN FETCH p.team t WHERE t.teamId = :teamId AND t.owner.userId = :ownerId")
    List<Player> findByTeamIdOwnedBy(@Param("teamId") Long teamId, @Param("ownerId") UUID ownerId);

    Optional<Player> findByTeamAndBackNumber(Team team, int backNumber);

    /** 팀의 정규 선수(guest=false) 또는 용병(guest=true) 수. 인원 제한을 따로 센다. */
    long countByTeamTeamIdAndGuest(Long teamId, boolean guest);

    @Query("SELECT p FROM Player p JOIN FETCH p.team WHERE p.playerId = :playerId")
    Optional<Player> findByIdWithTeam(@Param("playerId") Long playerId);

    /** 일괄 삭제 권한 확인용: 요청한 ID 중 이 팀 소속이면서 팀 주인이 이 사용자인 선수 ID만 돌려준다. (TeamAccess.canEdit과 같은 조건) */
    @Query("SELECT p.playerId FROM Player p WHERE p.playerId IN :ids "
            + "AND p.team.teamId = :teamId AND p.team.owner.userId = :ownerId")
    List<Long> findIdsInTeamOwnedBy(@Param("ids") Collection<Long> ids,
                                    @Param("teamId") Long teamId,
                                    @Param("ownerId") UUID ownerId);
}
