package com.lineupmaker.user.controller;

import com.lineupmaker.user.dto.*;
import com.lineupmaker.user.service.AccountLinkService;
import com.lineupmaker.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
    private final AccountLinkService accountLinkService;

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
                    + "처음 로그인하면 계정이 만들어집니다. 계정 연결을 하지 않았다면 같은 이메일이라도 카카오 계정과 구글 계정은 별개 계정입니다.")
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

    @Operation(summary = "내 정보 조회", description = "identities에 연결된 로그인 수단(카카오·구글)과 각 수단의 이메일이 연결한 순서로 들어 있습니다.")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/info")
    public ResponseEntity<InfoResponse> getUserInfo(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        return ResponseEntity.ok(userService.getInfo(userId));
    }

    @Operation(summary = "계정 연결 (카카오·구글)",
            description = "로그인한 계정에 다른 로그인 수단을 연결합니다. 본문은 소셜 로그인과 같습니다. "
                    + "연결하면 어느 쪽으로 로그인해도 같은 계정입니다.\n\n"
                    + "- 그 수단으로 만든 계정이 없으면 바로 연결합니다 (200 `LINKED`).\n"
                    + "- 이미 이 계정에 연결되어 있으면 200 `ALREADY_LINKED`.\n"
                    + "- 그 수단으로 만든 다른 계정이 있고 팀이 없으면, 그 계정을 지우고 연결합니다 (200 `LINKED`).\n"
                    + "- 다른 계정에 팀이 있으면 409 `MERGE_REQUIRED`와 두 계정의 팀 목록을 줍니다. "
                    + "사용자가 확인하면 `mergeToken`과 남길 팀으로 `POST /api/auth/link/merge`를 호출합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "연결됨",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = LinkResponse.class))),
            @ApiResponse(responseCode = "409", description = "다른 계정에 팀이 있어 합치기가 필요함",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MergeRequiredResponse.class))),
            @ApiResponse(responseCode = "400", description = "잘못된 토큰, 이미 같은 종류의 다른 계정이 연결됨",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "같은 종류의 다른 계정이 이미 연결됨",
                                    value = "{\"status\": 400, \"message\": \"이미 다른 구글 계정이 연결되어 있습니다.\"}"),
                            @ExampleObject(name = "두 계정에 같은 종류의 수단이 있음",
                                    value = "{\"status\": 400, \"message\": \"합치려는 계정에 다른 카카오 계정이 연결되어 있어 합칠 수 없습니다.\"}")
                    }))
    })
    @PostMapping("/link")
    public ResponseEntity<?> link(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails,
                                  @RequestBody SocialLoginRequest request) {
        AccountLinkService.LinkResult result = accountLinkService.link(UUID.fromString(userDetails.getUsername()), request);
        if (result.mergeRequired() != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(result.mergeRequired());
        }
        return ResponseEntity.ok(result.linked());
    }

    @Operation(summary = "계정 합치기",
            description = "계정 연결의 409 응답 뒤에 호출합니다. 두 계정의 팀 중 `keepCount`개를 `keepTeamIds`로 보내면, "
                    + "고른 팀과 다른 계정의 로그인 수단을 이 계정으로 옮기고 다른 계정을 삭제합니다. "
                    + "고르지 않은 팀은 선수·라인업과 함께 삭제되며 되돌릴 수 없습니다. "
                    + "`mergeToken`은 10분 동안 유효합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "합침 (status `MERGED`)"),
            @ApiResponse(responseCode = "400", description = "만료된 mergeToken, 남길 팀 개수·ID 오류",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "mergeToken 만료·이미 사용됨",
                                    value = "{\"status\": 400, \"message\": \"계정 합치기 요청이 만료되었습니다. 다시 연결해 주세요.\"}"),
                            @ExampleObject(name = "남길 팀 오류",
                                    value = "{\"status\": 400, \"message\": \"남길 팀을 두 계정의 팀 중에서 2개 골라 주세요.\"}")
                    }))
    })
    @PostMapping("/link/merge")
    public ResponseEntity<LinkResponse> merge(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails,
                                              @RequestBody MergeRequest request) {
        return ResponseEntity.ok(accountLinkService.merge(UUID.fromString(userDetails.getUsername()), request));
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
