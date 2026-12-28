package com.lineupmaker.user.controller;

import com.lineupmaker.user.dto.*;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    // [비활성화] 서비스는 카카오 로그인만 허용한다. 이메일 회원가입/로그인 엔드포인트는 막아 둔다.
    // 다시 열려면 아래 두 메서드와 SecurityConfig의 permitAll 경로 주석을 함께 해제한다.
//    @Operation(summary = "회원가입")
//    @PostMapping("/signup")
//    public ResponseEntity<String> signup(@RequestBody SignUpRequest request) {
//        userService.signup(request);
//        return ResponseEntity.ok("회원가입이 성공적으로 완료되었습니다.");
//    }
//
//    @Operation(summary = "로그인")
//    @PostMapping("/login")
//    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
//        LoginResponse response = userService.login(request);
//        return ResponseEntity.ok(response);
//    }

    @Operation(summary = "소셜 로그인 (카카오·구글)",
            description = "카카오는 `{\"provider\":\"kakao\",\"accessToken\":\"...\"}`, "
                    + "구글은 `{\"provider\":\"google\",\"idToken\":\"...\"}`로 보냅니다. "
                    + "처음 로그인하면 계정이 만들어집니다. 같은 이메일이라도 카카오 계정과 구글 계정은 별개 계정입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "로그인 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 토큰 또는 지원하지 않는 provider",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "구글 토큰 오류 (만료·서명 불일치·다른 앱의 토큰)",
                                    value = "{\"status\": 400, \"message\": \"유효하지 않은 구글 토큰입니다.\"}"),
                            @ExampleObject(name = "카카오 토큰 오류",
                                    value = "{\"status\": 400, \"message\": \"유효하지 않은 카카오 토큰입니다.\"}")
                    })),
            @ApiResponse(responseCode = "503", description = "카카오·구글 서버 응답 지연",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 503, \"message\": \"구글 서버 응답이 원활하지 않습니다. 잠시 후 다시 시도해 주세요.\"}")))
    })
    @PostMapping("/social-login")
    public ResponseEntity<LoginResponse> socialLogin(@RequestBody SocialLoginRequest request) {
        LoginResponse response = userService.socialLogin(request);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "내 정보 조회")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/info")
    public ResponseEntity<InfoResponse> getUserInfo(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        Users user = userService.findById(userId);

        InfoResponse response = InfoResponse.builder()
                .username(user.getUsername())
                .email(user.getEmail())
                .build();

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "토큰 갱신 (Access & Refresh)", description = "유효한 Refresh Token을 사용하여 새로운 Access Token과 Refresh Token을 모두 재발급받습니다. "
            + "Authorization 헤더는 필요 없으며, 만료된 Access Token이 붙어 있어도 갱신됩니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "새 Access Token과 Refresh Token 발급"),
            @ApiResponse(responseCode = "401", description = "Refresh Token으로 갱신할 수 없음. 클라이언트는 다시 로그인해야 합니다.",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "형식 오류·서명 불일치·만료·빈 값",
                                    value = "{\"status\": 401, \"message\": \"유효하지 않거나 만료된 Refresh Token입니다.\"}"),
                            @ExampleObject(name = "로그아웃·탈퇴로 삭제됨",
                                    value = "{\"status\": 401, \"message\": \"등록되지 않은 Refresh Token입니다.\"}"),
                            @ExampleObject(name = "저장된 토큰과 다름 (저장된 토큰도 무효화)",
                                    value = "{\"status\": 401, \"message\": \"토큰 값이 일치하지 않습니다. (탈취 의심)\"}")
                    }))
    })
    @PostMapping("/refresh")
    public ResponseEntity<TokenRefreshResponse> refresh(@RequestBody TokenRefreshRequest request) {
        TokenRefreshResponse response = userService.refreshAccessToken(request.getRefreshToken());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "로그아웃")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(description = "로그아웃할 사용자의 Access Token", required = true)
            @RequestHeader("Authorization") String authorizationHeader) {

        if (StringUtils.hasText(authorizationHeader) && authorizationHeader.startsWith("Bearer ")) {
            String accessToken = authorizationHeader.substring(7);
            userService.logout(accessToken);
        }
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "회원 탈퇴")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/withdraw")
    public ResponseEntity<Void> withdraw(
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody(required = false) WithdrawRequest request) {

        UUID userId = UUID.fromString(userDetails.getUsername());
        String password = (request != null) ? request.getPassword() : null;
        userService.withdraw(userId, password);
        return ResponseEntity.noContent().build();
    }
}
