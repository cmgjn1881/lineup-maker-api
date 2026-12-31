package com.lineupmaker.user.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 카카오 닉네임이 없어도(프로필 제공 미동의 등) 로그인이 500으로 실패하지 않고 이름을 정한다. 규칙은 구글과 같다. */
class KakaoUsernameTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private KakaoApiService.KakaoUserInfo kakao(String json) throws Exception {
        return objectMapper.readValue(json, KakaoApiService.KakaoUserInfo.class);
    }

    @Test
    void usesNicknameWhenPresent() throws Exception {
        assertThat(SocialTokenVerifier.kakaoUsername(kakao(
                "{\"id\":\"1\",\"kakao_account\":{\"profile\":{\"nickname\":\" 홍길동 \"},\"email\":\"me@kakao.com\"}}")))
                .isEqualTo("홍길동");
    }

    @Test
    void fallsBackToEmailThenDefault() throws Exception {
        // 프로필 없음 → 이메일 앞부분
        assertThat(SocialTokenVerifier.kakaoUsername(kakao(
                "{\"id\":\"1\",\"kakao_account\":{\"email\":\"me@kakao.com\"}}")))
                .isEqualTo("me");
        // kakao_account 자체가 없음 → 기본 이름
        assertThat(SocialTokenVerifier.kakaoUsername(kakao("{\"id\":\"1\"}")))
                .isEqualTo(SocialTokenVerifier.DEFAULT_KAKAO_USERNAME);
        // 닉네임이 빈 값 → 기본 이름
        assertThat(SocialTokenVerifier.kakaoUsername(kakao(
                "{\"id\":\"1\",\"kakao_account\":{\"profile\":{\"nickname\":\" \"}}}")))
                .isEqualTo(SocialTokenVerifier.DEFAULT_KAKAO_USERNAME);
    }

    @Test
    void cutsLongNicknameToColumnLength() throws Exception {
        String longName = "가".repeat(60);
        assertThat(SocialTokenVerifier.kakaoUsername(kakao(
                "{\"id\":\"1\",\"kakao_account\":{\"profile\":{\"nickname\":\"" + longName + "\"}}}")))
                .hasSize(SocialTokenVerifier.USERNAME_MAX_LENGTH);
    }
}
