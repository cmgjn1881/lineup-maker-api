package com.lineupmaker.formation.repository;

/** 썸네일 조회용 프로젝션. 엔티티 전체 대신 필요한 세 컬럼만 읽는다. */
public interface FormationThumbnailRow {
    Long getFormationId();

    Integer getCoordX();

    Integer getCoordY();
}
