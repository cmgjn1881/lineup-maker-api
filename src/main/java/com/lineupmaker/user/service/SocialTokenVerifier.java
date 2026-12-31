package com.lineupmaker.user.service;

import com.lineupmaker.user.dto.SocialLoginRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 카카오 Access Token·구글 ID 토큰을 검증해 로그인 수단의 사용자 정보로 바꾼다.
 * 소셜 로그인과 계정 연결이 같이 쓴다. 외부 호출이 있으므로 트랜잭션 밖에서 부른다.
 */
@Service
@RequiredArgsConstructor
public class SocialTokenVerifier {

    static final int USERNAME_MAX_LENGTH = 50;
    static final String DEFAULT_GOOGLE_USERNAME = "구글 사용자";
    static final String DEFAULT_KAKAO_USERNAME = "카카오 사용자";

    private final KakaoApiService kakaoApiService;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;

    public SocialProfile verify(SocialLoginRequest request) {
        if ("kakao".equalsIgnoreCase(request.getProvider())) {
            KakaoApiService.KakaoUserInfo kakao = kakaoApiService.getUserInfo(request.getAccessToken());
            return new SocialProfile("kakao", kakao.getId(), kakao.getEmail(), kakaoUsername(kakao));
        }
        if ("google".equalsIgnoreCase(request.getProvider())) {
            GoogleIdTokenVerifier.GoogleUserInfo google = googleIdTokenVerifier.verify(request.getIdToken());
            return new SocialProfile("google", google.id(), google.email(), googleUsername(google));
        }
        throw new IllegalArgumentException("지원하지 않는 소셜 로그인입니다.");
    }

    /** 구글 이름 → 이메일 앞부분 → 기본값 순으로 쓰고, DB 길이(50자)에 맞춰 자른다. */
    static String googleUsername(GoogleIdTokenVerifier.GoogleUserInfo google) {
        return username(google.name(), google.email(), DEFAULT_GOOGLE_USERNAME);
    }

    /**
     * 카카오 닉네임 → 이메일 앞부분 → 기본값 순으로 쓴다. 규칙은 구글과 같다.
     * 닉네임이 없으면(프로필 제공 미동의 등) users.username NOT NULL에 걸려 로그인이 500으로 실패했다.
     */
    static String kakaoUsername(KakaoApiService.KakaoUserInfo kakao) {
        return username(kakao.getNickname(), kakao.getEmail(), DEFAULT_KAKAO_USERNAME);
    }

    private static String username(String name, String email, String defaultName) {
        if (!StringUtils.hasText(name) && StringUtils.hasText(email)) {
            int at = email.indexOf('@');
            name = at < 0 ? email : email.substring(0, at);
        }
        if (!StringUtils.hasText(name)) {
            return defaultName;
        }
        name = name.trim();
        if (name.codePointCount(0, name.length()) > USERNAME_MAX_LENGTH) {
            name = name.substring(0, name.offsetByCodePoints(0, USERNAME_MAX_LENGTH));
        }
        return name;
    }

    /** 화면·오류 메시지용 이름 */
    public static String label(String provider) {
        return switch (provider) {
            case "kakao" -> "카카오";
            case "google" -> "구글";
            default -> provider;
        };
    }
}
