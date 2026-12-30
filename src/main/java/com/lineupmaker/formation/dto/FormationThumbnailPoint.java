package com.lineupmaker.formation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

/**
 * 포메이션 목록 썸네일용 선수 위치. 좌표 범위는 상세 조회와 같은 0~1000.
 * 썸네일에 유니폼 셔츠를 그릴 수 있도록 등번호와 포지션(GK 색 구분용), 용병 여부를 함께 담는다.
 * 이름 등 나머지 선수 정보는 상세 조회에서 받는다.
 */
@Getter
@Schema(description = "썸네일의 선수 한 명 (1쿼터). 이름 등 나머지 정보는 상세 조회에서 받습니다.")
public class FormationThumbnailPoint {
    @Schema(description = "X 좌표 (0~1000, 상세 조회와 같은 기준)", example = "500")
    private final Integer coordX;

    @Schema(description = "Y 좌표 (0~1000, 상세 조회와 같은 기준)", example = "930")
    private final Integer coordY;

    @Schema(description = "셔츠에 표시할 등번호 (1~99)", example = "1")
    private final Integer backNumber;

    @Schema(description = "선수 포지션. \"GK\"면 골키퍼 셔츠 색으로 구분합니다.", example = "GK")
    private final String position;

    @Schema(description = "용병 여부. true면 용병 셔츠로 구분합니다.", example = "false")
    private final boolean guest;

    public FormationThumbnailPoint(Integer coordX, Integer coordY, Integer backNumber, String position, boolean guest) {
        this.coordX = coordX;
        this.coordY = coordY;
        this.backNumber = backNumber;
        this.position = position;
        this.guest = guest;
    }
}
