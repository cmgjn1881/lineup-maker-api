package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationQuarterReferee;

import java.util.List;

/** 쿼터별 심판을 한꺼번에 저장한다. FormationQuarterRefereeRepository에 붙여 쓴다. (이유는 FormationPlayerBatchRepository 참고) */
public interface FormationQuarterRefereeBatchRepository {

    void insertAll(List<FormationQuarterReferee> referees);
}
