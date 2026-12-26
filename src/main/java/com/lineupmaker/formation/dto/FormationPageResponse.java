package com.lineupmaker.formation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.util.List;

/**
 * 포메이션 목록 한 페이지 (무한 스크롤용).
 * 다음 페이지가 있는지(hasNext)와 팀의 전체 포메이션 수(totalCount)를 함께 알려 준다.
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

    @Schema(description = "이 팀의 전체 포메이션 수. 어느 페이지를 요청해도 같은 값입니다.", example = "23")
    private final long totalCount;

    public FormationPageResponse(List<FormationListResponse> content, int page, int size, boolean hasNext, long totalCount) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.hasNext = hasNext;
        this.totalCount = totalCount;
    }
}
