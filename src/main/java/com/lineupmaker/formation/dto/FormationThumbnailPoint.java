package com.lineupmaker.formation.dto;

import lombok.Getter;

/**
 * 포메이션 목록 썸네일용 선수 위치. 좌표 범위는 상세 조회와 같은 0~1000.
 * 썸네일은 대형 모양만 보여주면 되므로 선수 정보는 담지 않는다.
 */
@Getter
public class FormationThumbnailPoint {
    private final Integer coordX;
    private final Integer coordY;

    public FormationThumbnailPoint(Integer coordX, Integer coordY) {
        this.coordX = coordX;
        this.coordY = coordY;
    }
}
