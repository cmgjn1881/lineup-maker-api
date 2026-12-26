package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.Formation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FormationRepository extends JpaRepository<Formation, Long> {

    List<Formation> findByUser_UserIdAndTeam_TeamId(UUID userId, Long teamId, Sort sort);

    /**
     * 페이지 단위 목록 (무한 스크롤). 전체 개수(totalCount)를 함께 알려 주려고 Page로 조회한다.
     * count 쿼리가 한 번 더 나가지만 formation(user_id, team_id) 인덱스를 타고, 팀당 최대 100개라 부담이 작다.
     * (첫 페이지에 전부 들어오거나 마지막 페이지처럼 개수를 알 수 있으면 Spring Data가 count 쿼리를 생략한다.)
     */
    Page<Formation> findByUser_UserIdAndTeam_TeamId(UUID userId, Long teamId, Pageable pageable);

    long countByTeamTeamId(Long teamId);

    /**
     * [Fetch Join 적용]
     * ID로 포메이션을 조회할 때, 연관된 User와 Team 엔티티를 함께 조회합니다.
     * LazyInitializationException을 방지합니다.
     */
    @Query("SELECT f FROM Formation f JOIN FETCH f.user JOIN FETCH f.team WHERE f.formationId = :id")
    Optional<Formation> findByIdWithUserAndTeam(@Param("id") Long id);

    /** 일괄 삭제 권한 확인용: 요청한 ID 중 이 사용자가 소유한 팀의 포메이션 ID만 돌려준다. */
    @Query("SELECT f.formationId FROM Formation f WHERE f.formationId IN :ids AND f.team.owner.userId = :ownerId")
    List<Long> findIdsOwnedBy(@Param("ids") Collection<Long> ids, @Param("ownerId") UUID ownerId);
}
