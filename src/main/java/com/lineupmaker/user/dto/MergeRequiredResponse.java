package com.lineupmaker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "연결하려는 로그인 수단에 팀이 있는 다른 계정이 있음. 합치기(POST /api/auth/link/merge)로 이어간다")
public record MergeRequiredResponse(
        @Schema(example = "MERGE_REQUIRED") String status,
        @Schema(description = "합치기 요청에 보낼 값. 10분 동안 유효") String mergeToken,
        @Schema(description = "mergeToken 유효 시간(초)", example = "600") long expiresInSeconds,
        @Schema(description = "연결하려는 로그인 수단", example = "google") String provider,
        @Schema(description = "다른 계정의 그 수단 이메일. 없을 수 있다", example = "haram@gmail.com") String otherEmail,
        @Schema(description = "합친 뒤 가질 수 있는 최대 팀 수", example = "2") int maxTeams,
        @Schema(description = "keepTeamIds로 골라야 하는 팀 수 = min(maxTeams, 두 계정의 팀 수 합)", example = "2") int keepCount,
        @Schema(description = "지금 계정의 팀") List<TeamSummary> myTeams,
        @Schema(description = "다른 계정의 팀") List<TeamSummary> otherTeams) {

    public record TeamSummary(@Schema(example = "1") Long teamId, @Schema(example = "FC 새벽") String name) {}
}
