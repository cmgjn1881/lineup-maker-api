package com.lineupmaker.formation.dto;

import com.lineupmaker.formation.entity.Formation;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.util.List;

/**
 * 홈의 "다가오는 경기" 카드. 목록 항목과 같은 형태에 어느 팀 경기인지(teamId, teamName)를 더한다.
 * 여러 팀 중에서 고르므로 팀 정보가 필요하다.
 */
@Getter
@Schema(description = "다가오는 경기 (목록 항목 + 팀 정보)")
public class FormationUpcomingResponse extends FormationListResponse {

    @Schema(description = "팀 ID", example = "3")
    private final Long teamId;

    @Schema(description = "팀 이름", example = "라인업 FC")
    private final String teamName;

    /** formation.team이 로딩된 상태여야 한다 (FormationRepository#findUpcoming이 함께 가져온다). */
    public FormationUpcomingResponse(Formation formation, List<FormationThumbnailPoint> thumbnail, Integer filledQuarters) {
        super(formation, thumbnail, filledQuarters);
        this.teamId = formation.getTeam().getTeamId();
        this.teamName = formation.getTeam().getName();
    }
}
