package com.lineupmaker.user.service;

import com.lineupmaker.common.exception.ExternalApiUnavailableException;
import com.lineupmaker.user.dto.LoginResponse;
import com.lineupmaker.user.dto.SocialLoginRequest;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.jwt.JwtTokenProvider;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import com.lineupmaker.user.repository.UserRepository;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 구글 로그인: ID 토큰 검증(서명·발급자·대상·만료)과 계정 생성·재로그인.
 * 구글 공개키 대신 테스트용 RSA 키로 서명하고, 같은 검사 규칙을 적용한다.
 */
class GoogleLoginTest {

    private static final String CLIENT_ID = "web-client.apps.googleusercontent.com";
    private static final KeyPair KEY = generateKey();
    private static final KeyPair OTHER_KEY = generateKey();

    private final GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(List.of(CLIENT_ID),
            NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build());

    private static KeyPair generateKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String token(KeyPair key, Consumer<JWTClaimsSet.Builder> customize) {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience(CLIENT_ID)
                .subject("109876543210")
                .claim("email", "me@gmail.com")
                .claim("email_verified", true)
                .claim("name", "홍길동")
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(Instant.now().plusSeconds(3600)));
        customize.accept(claims);
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
            jwt.sign(new RSASSASigner(key.getPrivate()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String validToken() {
        return token(KEY, c -> {});
    }

    // --- 토큰 검증

    @Test
    void validTokenReturnsUserInfo() {
        GoogleIdTokenVerifier.GoogleUserInfo info = verifier.verify(validToken());
        assertThat(info).isEqualTo(new GoogleIdTokenVerifier.GoogleUserInfo("109876543210", "me@gmail.com", "홍길동"));
    }

    @Test
    void acceptsIssuerWithoutScheme() {
        assertThat(verifier.verify(token(KEY, c -> c.issuer("accounts.google.com"))).id()).isEqualTo("109876543210");
    }

    @Test
    void rejectsInvalidTokens() {
        List<String> invalid = List.of(
                token(OTHER_KEY, c -> {}),                                              // 서명 불일치 (위조)
                token(KEY, c -> c.audience("other-app.apps.googleusercontent.com")),    // 다른 앱의 토큰
                token(KEY, c -> c.issuer("https://evil.example.com")),                  // 구글이 아닌 발급자
                token(KEY, c -> c.expirationTime(Date.from(Instant.now().minusSeconds(3600)))), // 만료
                token(KEY, c -> c.subject(null)),                                       // 사용자 ID 없음
                "not-a-jwt");
        for (String idToken : invalid) {
            assertThatThrownBy(() -> verifier.verify(idToken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("유효하지 않은 구글 토큰입니다.");
        }
    }

    @Test
    void rejectsMissingToken() {
        assertThatThrownBy(() -> verifier.verify(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("구글 ID 토큰(idToken)을 보내 주세요.");
    }

    @Test
    void unverifiedEmailIsNotStored() {
        assertThat(verifier.verify(token(KEY, c -> c.claim("email_verified", false))).email()).isNull();
    }

    @Test
    void notConfiguredRespondsUnavailable() {
        GoogleIdTokenVerifier unconfigured = new GoogleIdTokenVerifier(List.of(),
                NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build());
        assertThatThrownBy(() -> unconfigured.verify(validToken()))
                .isInstanceOf(ExternalApiUnavailableException.class);
    }

    @Test
    void parsesCommaSeparatedClientIds() {
        assertThat(GoogleIdTokenVerifier.parseClientIds(" a.apps , ,b.apps ")).containsExactly("a.apps", "b.apps");
        assertThat(GoogleIdTokenVerifier.parseClientIds("")).isEmpty();
    }

    // --- 사용자 이름

    @Test
    void usernameFallsBackToEmailThenDefaultAndFitsColumn() {
        assertThat(UserService.googleUsername(new GoogleIdTokenVerifier.GoogleUserInfo("1", "me@gmail.com", " 홍길동 ")))
                .isEqualTo("홍길동");
        assertThat(UserService.googleUsername(new GoogleIdTokenVerifier.GoogleUserInfo("1", "me@gmail.com", null)))
                .isEqualTo("me");
        assertThat(UserService.googleUsername(new GoogleIdTokenVerifier.GoogleUserInfo("1", null, " ")))
                .isEqualTo("구글 사용자");
        String longName = "가".repeat(60);
        assertThat(UserService.googleUsername(new GoogleIdTokenVerifier.GoogleUserInfo("1", null, longName)))
                .hasSize(50);
    }

    // --- 로그인 흐름

    private final UserRepository userRepository = mock(UserRepository.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
    private final UserService userService = new UserService(userRepository, null,
            new JwtTokenProvider(Base64.getEncoder().encodeToString(new byte[64]), 3600, 604800),
            refreshTokenRepository, null, null, verifier, transactionTemplate);

    @SuppressWarnings("unchecked")
    private void runTransactionsInline() {
        when(transactionTemplate.execute(any())).thenAnswer(inv -> ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(null));
    }

    @Test
    void firstGoogleLoginCreatesGoogleAccount() {
        runTransactionsInline();
        when(userRepository.findByProviderAndProviderId("google", "109876543210")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(Users.class))).thenAnswer(inv -> inv.getArgument(0));

        LoginResponse response = userService.socialLogin(new SocialLoginRequest("google", null, validToken()));

        assertThat(response.getUsername()).isEqualTo("홍길동");
        assertThat(response.getEmail()).isEqualTo("me@gmail.com");
        assertThat(response.getAccessToken()).isNotBlank();
        verify(userRepository).saveAndFlush(org.mockito.ArgumentMatchers.argThat(u ->
                "google".equals(u.getProvider()) && "109876543210".equals(u.getProviderId())));
    }

    @Test
    void returningGoogleUserLogsIntoSameAccount() {
        runTransactionsInline();
        Users existing = Users.builder().userId(java.util.UUID.randomUUID()).username("옛 이름")
                .provider("google").providerId("109876543210").build();
        when(userRepository.findByProviderAndProviderId(eq("google"), eq("109876543210"))).thenReturn(Optional.of(existing));

        LoginResponse response = userService.socialLogin(new SocialLoginRequest("GOOGLE", null, validToken()));

        assertThat(response.getUserId()).isEqualTo(existing.getUserId());
        assertThat(existing.getUsername()).isEqualTo("홍길동"); // 구글의 최신 이름으로 갱신
    }

    @Test
    void invalidGoogleTokenCreatesNothing() {
        assertThatThrownBy(() -> userService.socialLogin(new SocialLoginRequest("google", null, token(OTHER_KEY, c -> {}))))
                .hasMessage("유효하지 않은 구글 토큰입니다.");
        verify(transactionTemplate, org.mockito.Mockito.never()).execute(any());
    }

    @Test
    void unknownProviderIsRejected() {
        assertThatThrownBy(() -> userService.socialLogin(new SocialLoginRequest("naver", "x", null)))
                .hasMessage("지원하지 않는 소셜 로그인입니다.");
    }
}
