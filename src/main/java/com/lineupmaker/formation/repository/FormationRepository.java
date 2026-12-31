package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.user.entity.Users;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FormationRepository extends JpaRepository<Formation, Long> {

    /**
     * 페이지 단위 목록 (무한 스크롤). 전체 개수(totalCount)를 함께 알려 주려고 Page로 조회한다.
     * count 쿼리가 한 번 더 나가지만 formation(user_id, team_id) 인덱스를 타고, 팀당 최대 100개라 부담이 작다.
     * (첫 페이지에 전부 들어오거나 마지막 페이지처럼 개수를 알 수 있으면 Spring Data가 count 쿼리를 생략한다.)
     */
    Page<Formation> findByUser_UserIdAndTeam_TeamId(UUID userId, Long teamId, Pageable pageable);

    /**
     * 경기 날짜순 페이지 목록. 세 묶음으로 나눠 정렬한다.
     * 1) 다가오는 경기(경기 일시 >= now): 가까운 순  2) 지난 경기: 최근 순  3) 경기 날짜 없음: 맨 뒤
     * 같은 순서 안에서는 formationId로 한 번 더 정렬해 페이지 사이에 항목이 겹치거나 빠지지 않게 한다.
     * Sort(Pageable)로는 이 순서를 표현할 수 없어 쿼리에 직접 적는다. pageable에는 정렬을 넣지 않는다.
     */
    @Query(value = "SELECT f FROM Formation f WHERE f.user.userId = :userId AND f.team.teamId = :teamId "
            + "ORDER BY CASE WHEN f.matchAt IS NULL THEN 2 WHEN f.matchAt >= :now THEN 0 ELSE 1 END, "
            + "CASE WHEN f.matchAt >= :now THEN f.matchAt END ASC, "
            + "CASE WHEN f.matchAt < :now THEN f.matchAt END DESC, "
            + "f.formationId DESC",
            countQuery = "SELECT COUNT(f) FROM Formation f WHERE f.user.userId = :userId AND f.team.teamId = :teamId")
    Page<Formation> findPageOrderByMatchAt(@Param("userId") UUID userId, @Param("teamId") Long teamId,
                                           @Param("now") Instant now, Pageable pageable);

    long countByTeamTeamId(Long teamId);

    /** 포메이션을 팀과 함께 조회한다 (권한 확인에 팀 주인 ID가 필요하다). 수정용. */
    @Query("SELECT f FROM Formation f JOIN FETCH f.team WHERE f.formationId = :id")
    Optional<Formation> findByIdWithTeam(@Param("id") Long id);

    /**
     * 상세 조회용: 팀과 쿼터별 심판까지 한 번에 조회한다.
     * 심판은 LAZY라 따로 읽으면 DTO를 만들 때 쿼리가 한 번 더 나간다. 포메이션 하나라 컬렉션을 함께 가져와도 행이 늘지 않는다(최대 4줄).
     */
    @Query("SELECT f FROM Formation f JOIN FETCH f.team LEFT JOIN FETCH f.quarterReferees WHERE f.formationId = :id")
    Optional<Formation> findDetailById(@Param("id") Long id);

    /** 일괄 삭제 권한 확인용: 요청한 ID 중 이 사용자가 소유한 팀의 포메이션 ID만 돌려준다. (TeamAccess.canEdit과 같은 조건) */
    @Query("SELECT f.formationId FROM Formation f WHERE f.formationId IN :ids AND f.team.owner.userId = :ownerId")
    List<Long> findIdsOwnedBy(@Param("ids") Collection<Long> ids, @Param("ownerId") UUID ownerId);

    /**
     * 다가오는 경기: 이 사용자가 가진 모든 팀의 포메이션 중 경기 일시가 from 이후인 것을 가까운 순으로. (TeamAccess.canView와 같은 조건)
     * 응답에 팀 이름을 넣으므로 팀을 함께 가져온다. Pageable로 1건만 가져온다.
     */
    @Query("SELECT f FROM Formation f JOIN FETCH f.team t "
            + "WHERE t.owner.userId = :ownerId AND f.matchAt >= :from "
            + "ORDER BY f.matchAt ASC, f.formationId ASC")
    List<Formation> findUpcoming(@Param("ownerId") UUID ownerId, @Param("from") Instant from, Pageable pageable);

    /** 계정 합치기: 옮기는 팀의 포메이션 작성자도 새 주인으로 바꾼다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Formation f SET f.user = :to WHERE f.team.teamId IN :teamIds")
    int moveUserByTeamIds(@Param("teamIds") Collection<Long> teamIds, @Param("to") Users to);
}
