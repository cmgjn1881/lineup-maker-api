package com.lineupmaker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "계정 연결 결과")
public record LinkResponse(
        @Schema(description = "LINKED: 연결됨 / ALREADY_LINKED: 이미 이 계정에 연결됨 / MERGED: 두 계정을 합침",
                example = "LINKED") String status,
        @Schema(description = "연결된 로그인 수단 (연결한 순서)") List<IdentityResponse> identities) {
}
