package com.lineupmaker.formation.dto;

import com.lineupmaker.formation.entity.Formation;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

@Getter
@Schema(description = "포메이션 목록 항목 (팀 화면의 라인업 카드)")
public class FormationListResponse {
    @Schema(description = "포메이션 ID", example = "12")
    private final Long formationId;

    @Schema(description = "포메이션(경기) 이름", example = "12/20 vs 강남 유나이티드")
    private final String name;

    @Schema(description = "생성 시각 (UTC, ISO-8601)", example = "2026-12-19T03:00:00Z")
    private final Instant createdAt;

    @Schema(description = "마지막 수정 시각 (UTC, ISO-8601). 처음에는 생성 시각과 같습니다.", example = "2026-12-20T08:30:00Z")
    private final Instant updatedAt;

    /** 1쿼터 선수 위치. 목록 화면의 미니 피치 썸네일에 사용합니다. 배치가 없으면 빈 목록입니다. */
    @Schema(description = "1쿼터 선수 위치와 등번호·포지션·용병 여부. 미니 피치 썸네일에 사용합니다. 1쿼터 배치가 없으면 빈 목록입니다.")
    private final List<FormationThumbnailPoint> thumbnail;

    /** 선수가 한 명 이상 배치된 쿼터 수 (0~4). 목록의 "N/4쿼터 작성" 표시에 사용합니다. */
    @Schema(description = "선수가 한 명 이상 배치된 쿼터 수 (0~4). \"N/4쿼터 작성\" 표시에 사용합니다. 배치가 없으면 0입니다.",
            example = "3", minimum = "0", maximum = "4")
    private final Integer filledQuarters;

    /** 경기 일정 (선택). 홈의 "다가오는 경기"에 사용합니다. */
    @Schema(description = "경기 일시 (선택, UTC ISO-8601). 없으면 응답에서 빠집니다.", example = "2026-12-19T23:00:00Z")
    private final Instant matchAt;

    @Schema(description = "경기 장소 (선택). 없으면 응답에서 빠집니다.", example = "탄천 풋살장")
    private final String matchPlace;

    @Schema(description = "상대 팀 (선택). 없으면 응답에서 빠집니다.", example = "강남 유나이티드")
    private final String opponent;

    /**
     * Formation 엔티티를 받아 DTO를 생성하는 생성자입니다. (썸네일 없음)
     */
    public FormationListResponse(Formation formation) {
        this(formation, List.of(), 0);
    }

    public FormationListResponse(Formation formation, List<FormationThumbnailPoint> thumbnail, Integer filledQuarters) {
        this.formationId = formation.getFormationId();
        this.name = formation.getName();
        this.createdAt = formation.getCreatedAt().toInstant(ZoneOffset.UTC);
        this.updatedAt = formation.getUpdatedAt();
        this.thumbnail = thumbnail;
        this.filledQuarters = filledQuarters;
        this.matchAt = formation.getMatchAtInstant();
        this.matchPlace = formation.getMatchPlace();
        this.opponent = formation.getOpponent();
    }
}
