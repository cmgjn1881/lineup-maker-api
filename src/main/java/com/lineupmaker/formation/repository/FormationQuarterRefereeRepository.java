package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationQuarterReferee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface FormationQuarterRefereeRepository
        extends JpaRepository<FormationQuarterReferee, Long>, FormationQuarterRefereeBatchRepository {

    /** 포메이션의 쿼터별 심판 정보를 조회 없이 DELETE 한 번으로 모두 지운다. */
    @Modifying
    @Query("DELETE FROM FormationQuarterReferee r WHERE r.formation.formationId = :formationId")
    int deleteByFormationId(@Param("formationId") Long formationId);

    /** 여러 포메이션의 심판 정보를 DELETE 한 번으로 지운다 (포메이션 일괄 삭제용). */
    @Modifying
    @Query("DELETE FROM FormationQuarterReferee r WHERE r.formation.formationId IN :formationIds")
    int deleteByFormationIds(@Param("formationIds") Collection<Long> formationIds);
}
