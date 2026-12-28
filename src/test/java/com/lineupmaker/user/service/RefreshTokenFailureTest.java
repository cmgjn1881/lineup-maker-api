package com.lineupmaker.user.service;

import com.lineupmaker.common.exception.InvalidRefreshTokenException;
import com.lineupmaker.user.entity.RefreshToken;
import com.lineupmaker.user.jwt.JwtTokenProvider;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 리프레시 토큰으로 갱신할 수 없는 경우는 모두 InvalidRefreshTokenException(401)이어야 한다.
 * 예전에는 형식 오류·서명 불일치·만료가 500, 나머지가 400으로 섞여 있었다.
 */
class RefreshTokenFailureTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[64]);
    private static final String OTHER_SECRET = Base64.getEncoder().encodeToString("x".repeat(64).getBytes());
    private static final UUID USER_ID = UUID.randomUUID();

    private final JwtTokenProvider tokenProvider = new JwtTokenProvider(SECRET, 3600, 604800);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final UserService userService =
            new UserService(null, null, tokenProvider, refreshTokenRepository, null, null, null, null, null, null);

    private void assertUnauthorized(String refreshToken, String message) {
        assertThatThrownBy(() -> userService.refreshAccessToken(refreshToken))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessage(message);
    }

    @Test
    void malformedTokenIsUnauthorized() {
        assertUnauthorized("invalid", "유효하지 않거나 만료된 Refresh Token입니다.");
    }

    @Test
    void missingTokenIsUnauthorized() {
        assertUnauthorized(null, "유효하지 않거나 만료된 Refresh Token입니다.");
        assertUnauthorized("", "유효하지 않거나 만료된 Refresh Token입니다.");
    }

    @Test
    void tokenSignedWithAnotherKeyIsUnauthorized() {
        String forged = new JwtTokenProvider(OTHER_SECRET, 3600, 604800).createRefreshToken(USER_ID.toString());

        assertUnauthorized(forged, "유효하지 않거나 만료된 Refresh Token입니다.");
    }

    @Test
    void expiredTokenIsUnauthorized() {
        String expired = new JwtTokenProvider(SECRET, 3600, -60).createRefreshToken(USER_ID.toString());

        assertUnauthorized(expired, "유효하지 않거나 만료된 Refresh Token입니다.");
    }

    @Test
    void tokenNotStoredInRedisIsUnauthorized() {
        // 로그아웃·탈퇴로 Redis에서 지워진 경우
        String token = tokenProvider.createRefreshToken(USER_ID.toString());
        when(refreshTokenRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertUnauthorized(token, "등록되지 않은 Refresh Token입니다.");
    }

    @Test
    void tokenDifferentFromStoredOneIsUnauthorizedAndRevoked() {
        String token = tokenProvider.createRefreshToken(USER_ID.toString());
        when(refreshTokenRepository.findById(USER_ID)).thenReturn(Optional.of(
                RefreshToken.builder().userId(USER_ID).refreshToken("stored-other-token").expiration(604800L).build()));

        assertUnauthorized(token, "토큰 값이 일치하지 않습니다. (탈취 의심)");
        verify(refreshTokenRepository).deleteById(USER_ID);
    }

    @Test
    void validStoredTokenIssuesNewTokens() {
        String token = tokenProvider.createRefreshToken(USER_ID.toString());
        when(refreshTokenRepository.findById(USER_ID)).thenReturn(Optional.of(
                RefreshToken.builder().userId(USER_ID).refreshToken(token).expiration(604800L).build()));
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = userService.refreshAccessToken(token);

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRefreshToken()).isNotBlank();
    }
}
