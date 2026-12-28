package com.lineupmaker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class InfoResponse {
    private String username;
    private String email;

    @Schema(description = "연결된 로그인 수단 (연결한 순서). 카카오·구글을 모두 연결하면 2개")
    private List<IdentityResponse> identities;
}
