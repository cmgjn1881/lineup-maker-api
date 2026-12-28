package com.lineupmaker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "소셜 로그인 요청. 카카오는 accessToken, 구글은 idToken을 보냅니다.")
public class SocialLoginRequest {

    @Schema(description = "로그인 수단: kakao / google", example = "google")
    private String provider;

    @Schema(description = "카카오 Access Token (provider=kakao일 때)")
    private String accessToken;

    @Schema(description = "구글 ID 토큰 (provider=google일 때). 웹은 Google Identity Services의 credential, "
            + "Android는 Credential Manager의 GoogleIdTokenCredential.idToken 값입니다.")
    private String idToken;
}
