package com.lineupmaker.user.dto;

import com.lineupmaker.user.entity.UserIdentity;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "계정에 연결된 로그인 수단")
public record IdentityResponse(
        @Schema(description = "kakao / google", example = "google") String provider,
        @Schema(description = "그 수단의 이메일. 없을 수 있다", example = "haram@gmail.com") String email,
        @Schema(description = "연결한 시각 (기존 계정은 가입 시각)") Instant linkedAt) {

    public static IdentityResponse from(UserIdentity identity) {
        return new IdentityResponse(identity.getProvider(), identity.getEmail(), identity.getLinkedAt());
    }
}
