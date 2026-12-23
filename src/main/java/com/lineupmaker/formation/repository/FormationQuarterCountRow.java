package com.lineupmaker.formation.repository;

/** 목록 화면의 "N/4쿼터 작성" 표시용 프로젝션. 포메이션별로 선수가 배치된 쿼터 수를 담는다. */
public interface FormationQuarterCountRow {
    Long getFormationId();

    Long getFilledQuarters();
}
