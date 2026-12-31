package com.lineupmaker.formation.repository;

/**
 * 목록 항목(썸네일·작성 쿼터 수)을 만들 때 읽는 배치 한 줄. 엔티티 전체 대신 필요한 컬럼만 읽는다.
 * 모든 쿼터를 읽어 서비스에서 1쿼터는 썸네일로, 쿼터 종류 수는 "N/4쿼터 작성"으로 쓴다.
 */
public interface FormationListRow {
    Long getFormationId();

    Integer getQuarter();

    Integer getCoordX();

    Integer getCoordY();

    /** 셔츠에 표시할 등번호 */
    Integer getBackNumber();

    /** GK 셔츠 색 구분용 포지션 */
    String getPosition();

    /** 용병 여부 */
    boolean getGuest();
}
