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

    @Query("SELECT p FROM Player p JOIN FETCH p.team WHERE p.team.teamId = :teamId")
    List<Player> findByTeamTeamIdWithTeam(@Param("teamId") Long teamId);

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
