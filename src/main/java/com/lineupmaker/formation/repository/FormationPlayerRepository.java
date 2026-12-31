package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FormationPlayerRepository extends JpaRepository<FormationPlayer, Long>, FormationPlayerBatchRepository {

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
     * 포메이션의 선수 배치를 선수와 함께 조회한다 (배치마다 선수를 따로 조회하지 않는다).
     * @param formationId 조회할 포메이션의 ID
     * @return Player 정보가 포함된 FormationPlayer 목록
     */
    @Query("SELECT fp FROM FormationPlayer fp JOIN FETCH fp.player WHERE fp.formation.formationId = :formationId")
    List<FormationPlayer> findAllWithPlayerByFormationId(@Param("formationId") Long formationId);

    /**
     * 목록 항목용: 여러 포메이션의 모든 쿼터 배치를 좌표와 선수 등번호·포지션·용병 여부와 함께 한 번의 쿼리로 조회한다.
     * 서비스가 1쿼터는 썸네일로, 쿼터 종류 수는 "N/4쿼터 작성"으로 쓴다 (예전에는 두 쿼리로 나눠 DB를 두 번 오갔다).
     * 한 페이지(최대 50개) × 포메이션당 수십 줄이라 한 번에 읽어도 작다.
     * @param formationIds 조회할 포메이션 ID 목록 (비어 있으면 호출하지 않아야 한다)
     */
    @Query("SELECT fp.formation.formationId AS formationId, fp.quarter AS quarter, fp.coordX AS coordX, fp.coordY AS coordY, " +
            "p.backNumber AS backNumber, p.position AS position, p.guest AS guest " +
            "FROM FormationPlayer fp JOIN fp.player p " +
            "WHERE fp.formation.formationId IN :formationIds")
    List<FormationListRow> findListRowsByFormationIds(@Param("formationIds") Collection<Long> formationIds);
}
