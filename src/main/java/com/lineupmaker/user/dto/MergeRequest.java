package com.lineupmaker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "계정 합치기 요청")
public record MergeRequest(
        @Schema(description = "계정 연결(POST /api/auth/link)의 409 응답에 있던 값") String mergeToken,
        @Schema(description = "남길 팀 ID. 두 계정의 팀 중 keepCount개를 고른다. 고르지 않은 팀은 선수·라인업과 함께 삭제된다",
                example = "[1, 5]") List<Long> keepTeamIds) {
}
