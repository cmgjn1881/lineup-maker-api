package com.lineupmaker.user.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.lineupmaker.common.exception.ExternalApiUnavailableException;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Slf4j
@Service
public class KakaoApiService {

    // 카카오 응답이 멈췄을 때 요청 스레드가 무한정 묶이지 않도록 타임아웃을 둔다
    private static final ClientHttpRequestFactorySettings HTTP_SETTINGS = ClientHttpRequestFactorySettings.DEFAULTS
            .withConnectTimeout(Duration.ofSeconds(5))
            .withReadTimeout(Duration.ofSeconds(10));

    // WebFlux(Reactor Netty) 없이 동기 HTTP 클라이언트로 호출한다 (메모리 절약)
    private final RestClient restClient;
    private final String kakaoAdminKey;

    static final String KAKAO_UNAVAILABLE_MESSAGE = "카카오 서버 응답이 원활하지 않습니다. 잠시 후 다시 시도해 주세요.";

    public KakaoApiService(
            RestClient.Builder restClientBuilder,
            @Value("${kakao.admin.key}") String kakaoAdminKey,
            @Value("${kakao.api.base-url:https://kapi.kakao.com}") String kakaoApiBaseUrl) {
        this.restClient = restClientBuilder
                .baseUrl(kakaoApiBaseUrl)
                .requestFactory(ClientHttpRequestFactories.get(HTTP_SETTINGS))
                .build();
        this.kakaoAdminKey = kakaoAdminKey;
    }

    /**
     * 카카오 Access Token을 사용하여 사용자 정보를 가져옵니다.
     * @param accessToken 클라이언트로부터 받은 카카오 Access Token
     * @return 카카오 사용자 정보
     */
    public KakaoUserInfo getUserInfo(String accessToken) {
        try {
            return restClient.get()
                    .uri("/v2/user/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(KakaoUserInfo.class);
        } catch (ResourceAccessException | HttpServerErrorException e) {
            // 타임아웃·연결 실패·카카오 5xx: 토큰 문제가 아니라 카카오 쪽 장애이므로 503으로 구분한다
            log.warn("Kakao API unavailable while getting user info: {}", e.getMessage());
            throw new ExternalApiUnavailableException(KAKAO_UNAVAILABLE_MESSAGE, e);
        } catch (HttpClientErrorException e) {
            // 카카오 4xx: 만료되거나 잘못된 카카오 토큰. 클라이언트 문제라 경고 한 줄로 남긴다
            log.warn("Kakao rejected user info request: {}", e.getStatusCode());
            throw new IllegalArgumentException("유효하지 않은 카카오 토큰입니다.");
        } catch (Exception e) {
            // 그 밖의 예상하지 못한 실패(응답 형식 변경 등)는 원인을 찾을 수 있게 스택 트레이스를 남긴다
            log.error("Failed to get user info from Kakao.", e);
            throw new IllegalArgumentException("유효하지 않은 카카오 토큰입니다.");
        }
    }

    /**
     * [Admin Key] 카카오 사용자의 providerId를 사용하여 카카오 연결을 끊습니다 (Unlink).
     * @param providerId 우리 DB에 저장된 카카오 사용자의 고유 ID
     */
    public void unlinkUserWithAdminKey(String providerId) {
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("target_id_type", "user_id");
        formData.add("target_id", providerId);

        try {
            restClient.post()
                    .uri("/v1/user/unlink")
                    .header(HttpHeaders.AUTHORIZATION, "KakaoAK " + kakaoAdminKey)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Kakao user unlinked successfully with admin key for providerId: {}", providerId);
        } catch (Exception e) {
            log.error("Failed to unlink user from Kakao with admin key for providerId: {}", providerId, e);
            // 연결 끊기 실패 시에도 우리 서비스 탈퇴는 진행될 수 있도록 예외를 다시 던지지 않음
        }
    }

    /**
     * 카카오 사용자 정보를 담는 내부 DTO
     */
    @Getter
    public static class KakaoUserInfo {
        @JsonProperty("id")
        private String id;

        @JsonProperty("kakao_account")
        private KakaoAccount kakaoAccount;

        @Getter
        public static class KakaoAccount {
            @JsonProperty("profile")
            private Profile profile;

            @JsonProperty("email")
            private String email;

            @Getter
            public static class Profile {
                @JsonProperty("nickname")
                private String nickname;
            }
        }
        /** 프로필 제공에 동의하지 않았거나 응답에 없으면 null. 기본 이름은 SocialTokenVerifier가 정한다. */
        public String getNickname() {
            if (kakaoAccount == null || kakaoAccount.getProfile() == null) {
                return null;
            }
            return kakaoAccount.getProfile().getNickname();
        }

        public String getEmail() {
            if (kakaoAccount == null) {
                return null;
            }
            return kakaoAccount.getEmail();
        }
    }
}
