package com.lineupmaker.user.service;

/** 로그인 수단(카카오·구글)에서 받은 사용자 정보. providerId는 그 서비스의 바뀌지 않는 사용자 ID다. */
public record SocialProfile(String provider, String providerId, String email, String username) {}
