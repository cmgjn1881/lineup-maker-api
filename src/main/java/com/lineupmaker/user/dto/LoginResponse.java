package com.lineupmaker.user.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class LoginResponse {
    private final String accessToken;
    private final String refreshToken;
    private final UUID userId;
    private final String username;
    private final String email;
}
