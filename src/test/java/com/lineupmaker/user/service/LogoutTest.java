package com.lineupmaker.user.service;

import com.lineupmaker.user.jwt.JwtTokenProvider;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

/** 로그아웃하면 Access Token을 블랙리스트에 넣고 Refresh Token도 지운다. */
class LogoutTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[64]);
    private static final UUID USER_ID = UUID.randomUUID();

    private final JwtTokenProvider tokenProvider = new JwtTokenProvider(SECRET, 3600, 604800);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    @SuppressWarnings("unchecked")
    private final RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
    private final UserService userService =
            new UserService(null, null, tokenProvider, refreshTokenRepository, redisTemplate, null, null, null, null, null);

    @Test
    void logoutBlacklistsAccessTokenAndDeletesRefreshToken() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        String accessToken = tokenProvider.createToken(USER_ID.toString(), "USER");

        userService.logout(accessToken);

        verify(valueOps).set(eq("blacklist:" + accessToken), eq(USER_ID.toString()), anyLong(), eq(TimeUnit.MILLISECONDS));
        verify(refreshTokenRepository).deleteById(USER_ID);
    }

    @Test
    void invalidAccessTokenChangesNothing() {
        userService.logout("invalid-token");

        verify(refreshTokenRepository, never()).deleteById(any());
    }
}
