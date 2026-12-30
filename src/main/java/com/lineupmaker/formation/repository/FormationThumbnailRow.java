package com.lineupmaker.formation.repository;

/** 썸네일 조회용 프로젝션. 엔티티 전체 대신 필요한 컬럼만 읽는다. */
public interface FormationThumbnailRow {
    Long getFormationId();

    Integer getCoordX();

    Integer getCoordY();

    /** 셔츠에 표시할 등번호 */
    Integer getBackNumber();

    /** GK 셔츠 색 구분용 포지션 */
    String getPosition();

    /** 용병 여부 */
    boolean getGuest();
}
