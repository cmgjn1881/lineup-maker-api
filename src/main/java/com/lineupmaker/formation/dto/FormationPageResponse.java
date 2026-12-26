package com.lineupmaker.formation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.util.List;

/**
 * 포메이션 목록 한 페이지 (무한 스크롤용).
 * 전체 개수는 세지 않고, 다음 페이지가 있는지(hasNext)만 알려 준다.
 * Spring의 Page/Slice를 그대로 응답하지 않는 이유: 버전에 따라 JSON 모양이 바뀔 수 있어서 형태를 고정한다.
 */
@Getter
@Schema(description = "포메이션 목록 한 페이지 (무한 스크롤용)")
public class FormationPageResponse {

    @Schema(description = "이 페이지의 포메이션 목록")
    private final List<FormationListResponse> content;

    @Schema(description = "현재 페이지 번호 (0부터 시작)", example = "0")
    private final int page;

    @Schema(description = "페이지 크기", example = "10")
    private final int size;

    @Schema(description = "다음 페이지가 있으면 true. false면 더 불러오지 않습니다.", example = "true")
    private final boolean hasNext;

    public FormationPageResponse(List<FormationListResponse> content, int page, int size, boolean hasNext) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.hasNext = hasNext;
    }
}
