package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FormationPlayerRepository extends JpaRepository<FormationPlayer, Long> {

    /** 포메이션의 배치를 조회 없이 DELETE 한 번으로 모두 지운다. */
    @Modifying
    @Query("DELETE FROM FormationPlayer fp WHERE fp.formation.formationId = :formationId")
    int deleteByFormationId(@Param("formationId") Long formationId);

    /** 여러 포메이션의 배치를 DELETE 한 번으로 지운다 (포메이션 일괄 삭제용). */
    @Modifying
    @Query("DELETE FROM FormationPlayer fp WHERE fp.formation.formationId IN :formationIds")
    int deleteByFormationIds(@Param("formationIds") Collection<Long> formationIds);

    /** 여러 선수의 배치를 DELETE 한 번으로 지운다 (선수 일괄 삭제용). */
    @Modifying
    @Query("DELETE FROM FormationPlayer fp WHERE fp.player.playerId IN :playerIds")
    int deleteByPlayerIds(@Param("playerIds") Collection<Long> playerIds);

    /**
     * [Fetch Join 적용]
     * 특정 포메이션에 속한 모든 선수 배치 정보를 가져올 때, 연관된 Player 엔티티를 함께 조회합니다.
     * 이를 통해 N+1 쿼리 문제를 해결하고, LazyInitializationException을 방지합니다.
     * @param formationId 조회할 포메이션의 ID
     * @return Player 정보가 포함된 FormationPlayer 목록
     */
    @Query("SELECT fp FROM FormationPlayer fp JOIN FETCH fp.player WHERE fp.formation.formationId = :formationId")
    List<FormationPlayer> findAllWithPlayerByFormationId(@Param("formationId") Long formationId);

    /**
     * 목록 썸네일용: 여러 포메이션의 1쿼터 좌표와 선수 등번호·포지션을 한 번의 쿼리로 조회합니다.
     * 포메이션마다 따로 조회하는 N+1을 피하기 위해 IN 절을 사용합니다.
     * @param formationIds 조회할 포메이션 ID 목록 (비어 있으면 호출하지 않아야 합니다)
     */
    @Query("SELECT fp.formation.formationId AS formationId, fp.coordX AS coordX, fp.coordY AS coordY, " +
            "p.backNumber AS backNumber, p.position AS position " +
            "FROM FormationPlayer fp JOIN fp.player p " +
            "WHERE fp.formation.formationId IN :formationIds AND fp.quarter = 1")
    List<FormationThumbnailRow> findFirstQuarterPointsByFormationIds(@Param("formationIds") Collection<Long> formationIds);

    /**
     * 목록의 "N/4쿼터 작성" 표시용: 포메이션별로 선수가 한 명 이상 배치된 쿼터 수를 한 번의 쿼리로 조회합니다.
     * 배치가 하나도 없는 포메이션은 결과에 없습니다 (0으로 처리).
     * @param formationIds 조회할 포메이션 ID 목록 (비어 있으면 호출하지 않아야 합니다)
     */
    @Query("SELECT fp.formation.formationId AS formationId, COUNT(DISTINCT fp.quarter) AS filledQuarters " +
            "FROM FormationPlayer fp WHERE fp.formation.formationId IN :formationIds " +
            "GROUP BY fp.formation.formationId")
    List<FormationQuarterCountRow> countFilledQuartersByFormationIds(@Param("formationIds") Collection<Long> formationIds);
}
