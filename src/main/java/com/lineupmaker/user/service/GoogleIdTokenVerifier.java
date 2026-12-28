package com.lineupmaker.user.service;

import com.lineupmaker.common.exception.ExternalApiUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 구글 로그인: 웹(Google Identity Services)과 Android(Credential Manager)가 받은 구글 ID 토큰을 검증한다.
 *
 * <p>구글 공개키(JWKS)로 서명을 확인하고, 발급자(iss)·대상(aud = 우리 Client ID)·만료(exp)를 검사한다.
 * 공개키는 처음 한 번 받아 캐시하므로 로그인마다 구글 API를 호출하지 않는다.
 * Client Secret은 필요 없다.
 *
 * <p>Android는 Credential Manager의 serverClientId에 <b>웹</b> Client ID를 넣으므로, 웹과 Android 모두
 * aud가 웹 Client ID인 토큰이 온다. 다른 Client ID도 허용해야 하면 GOOGLE_CLIENT_IDS에 쉼표로 이어 쓴다.
 */
@Slf4j
@Service
public class GoogleIdTokenVerifier {

    static final String JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    static final String INVALID_TOKEN_MESSAGE = "유효하지 않은 구글 토큰입니다.";
    static final String UNAVAILABLE_MESSAGE = "구글 서버 응답이 원활하지 않습니다. 잠시 후 다시 시도해 주세요.";
    static final String NOT_CONFIGURED_MESSAGE = "구글 로그인을 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.";

    // 구글 공개키를 받을 때 요청 스레드가 무한정 묶이지 않도록 타임아웃을 둔다 (카카오와 같은 값)
    private static final ClientHttpRequestFactorySettings HTTP_SETTINGS = ClientHttpRequestFactorySettings.DEFAULTS
            .withConnectTimeout(Duration.ofSeconds(5))
            .withReadTimeout(Duration.ofSeconds(10));

    private final List<String> clientIds;
    private final JwtDecoder decoder;

    // 생성자가 두 개라 Spring이 쓸 생성자를 지정한다 (없으면 빈 생성에 실패해 로그인 API 전체가 500이 된다)
    @Autowired
    public GoogleIdTokenVerifier(@Value("${google.client-ids:}") String clientIds) {
        this(parseClientIds(clientIds),
                NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI)
                        .restOperations(new RestTemplate(ClientHttpRequestFactories.get(HTTP_SETTINGS)))
                        .build());
    }

    /** 테스트용: 공개키를 직접 넣은 디코더를 쓴다. 검사 규칙은 같다. */
    GoogleIdTokenVerifier(List<String> clientIds, JwtDecoder decoder) {
        this.clientIds = clientIds;
        this.decoder = decoder;
        if (decoder instanceof NimbusJwtDecoder nimbus) {
            nimbus.setJwtValidator(validator(clientIds));
        }
        if (clientIds.isEmpty()) {
            log.warn("GOOGLE_CLIENT_IDS is not set. Google login is disabled.");
        }
    }

    static List<String> parseClientIds(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split(",")).map(String::trim).filter(StringUtils::hasText).toList();
    }

    static OAuth2TokenValidator<Jwt> validator(List<String> clientIds) {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>("iss", iss -> iss != null && ISSUERS.contains(iss.toString())),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.stream().anyMatch(clientIds::contains)));
    }

    public GoogleUserInfo verify(String idToken) {
        if (clientIds.isEmpty()) {
            // 서버 설정 문제. 사용자 잘못이 아니므로 503으로 응답한다
            log.error("Google login requested but GOOGLE_CLIENT_IDS is not set.");
            throw new ExternalApiUnavailableException(NOT_CONFIGURED_MESSAGE, null);
        }
        if (!StringUtils.hasText(idToken)) {
            throw new IllegalArgumentException("구글 ID 토큰(idToken)을 보내 주세요.");
        }

        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (BadJwtException e) {
            // 서명 불일치·만료·다른 앱의 토큰(aud)·형식 오류. 클라이언트 문제라 경고 한 줄로 남긴다
            log.warn("Invalid Google ID token: {}", e.getMessage());
            throw new IllegalArgumentException(INVALID_TOKEN_MESSAGE);
        } catch (JwtException e) {
            // 구글 공개키를 받지 못함(타임아웃·연결 실패 등). 구글 쪽 장애이므로 503으로 구분한다
            log.warn("Google JWK set unavailable: {}", e.getMessage());
            throw new ExternalApiUnavailableException(UNAVAILABLE_MESSAGE, e);
        }

        String subject = jwt.getSubject();
        if (!StringUtils.hasText(subject)) {
            log.warn("Google ID token without subject");
            throw new IllegalArgumentException(INVALID_TOKEN_MESSAGE);
        }
        // 구글이 확인한 이메일만 저장한다
        String email = Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")) ? jwt.getClaimAsString("email") : null;
        return new GoogleUserInfo(subject, email, jwt.getClaimAsString("name"));
    }

    /** 구글 사용자 정보. id는 구글 계정 고유 ID(sub)이며 바뀌지 않는다. email·name은 없을 수 있다. */
    public record GoogleUserInfo(String id, String email, String name) {}
}
