package com.lineupmaker.formation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.lineupmaker.formation.entity.Formation;
import lombok.Getter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Getter
public class FormationResponse {
    private final Long formationId;
    private final String name;
    private final Instant createdAt;
    private final Instant updatedAt;

    // Team Information
    private final Long teamId;
    private final String teamName;

    // Placement List
    @Schema(description = "쿼터별 심판 정보. Key는 쿼터(1~4), Value는 심판 이름입니다.",
            example = "{\"1\": \"홍길동\", \"2\": \"김철수\", \"3\": \"홍길동\", \"4\": \"이영희\"}")
    private final List<FormationPlayerResponse> placements;

    // Referee Information
    private final Map<Integer, String> referees;

    // Match Schedule (모두 비어 있을 수 있음)
    private final Instant matchAt;
    private final String matchPlace;
    private final String opponent;

    public FormationResponse(Formation formation, List<FormationPlayerResponse> placements) {
        this.formationId = formation.getFormationId();
        this.name = formation.getName();
        this.createdAt = formation.getCreatedAt().toInstant(ZoneOffset.UTC);
        this.updatedAt = formation.getUpdatedAt();

        this.teamId = formation.getTeam().getTeamId();
        this.teamName = formation.getTeam().getName();

        this.placements = placements;
        this.matchAt = formation.getMatchAtInstant();
        this.matchPlace = formation.getMatchPlace();
        this.opponent = formation.getOpponent();

        this.referees = formation.getQuarterReferees().stream()
                .collect(Collectors.toMap(
                        qr -> qr.getQuarter(),
                        qr -> qr.getRefereeName()
                ));
    }
}
