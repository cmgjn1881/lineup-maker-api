package com.lineupmaker.team.repository;

import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamRepository extends JpaRepository<Team, Long> {

    @Query("SELECT t FROM Team t JOIN FETCH t.owner WHERE t.owner.userId = :ownerId")
    List<Team> findByOwnerUserIdWithUser(@Param("ownerId") UUID ownerId);

    long countByOwnerUserId(UUID ownerId);

    @Query("SELECT t FROM Team t JOIN FETCH t.owner WHERE t.teamId = :teamId")
    Optional<Team> findByIdWithUser(@Param("teamId") Long teamId);

    @EntityGraph(attributePaths = {"owner"})
    List<Team> findByOwner_UserId(UUID userId, Sort sort);

    /** 계정 합치기: 팀 주인을 바꾼다. 포메이션의 user_id도 함께 바꿔야 한다 (FormationRepository.moveUserByTeamIds). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Team t SET t.owner = :to WHERE t.teamId IN :teamIds")
    int moveOwner(@Param("teamIds") Collection<Long> teamIds, @Param("to") Users to);
}
