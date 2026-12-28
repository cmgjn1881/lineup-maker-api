package com.lineupmaker.user.service;

import com.lineupmaker.common.exception.InvalidRefreshTokenException;
import com.lineupmaker.user.dto.*;
import com.lineupmaker.user.entity.RefreshToken;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.jwt.JwtTokenProvider;
import com.lineupmaker.user.repository.RefreshTokenRepository;
import com.lineupmaker.user.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final KakaoApiService kakaoApiService;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final TransactionTemplate transactionTemplate;

    @Transactional
    public void signup(SignUpRequest request) {
        userRepository.findByEmail(request.getEmail()).ifPresentOrElse(
                existingUser -> {
                    if ("WITHDRAWN".equals(existingUser.getStatus())) {
                        existingUser.activate();
                        existingUser.updatePassword(passwordEncoder.encode(request.getPassword()));
                        existingUser.updateUsername(request.getUsername());
                        userRepository.save(existingUser);
                    } else {
                        throw new IllegalArgumentException("이미 사용 중인 이메일입니다.");
                    }
                },
                () -> {
                    Users newUser = Users.builder()
                            .userId(UUID.randomUUID())
                            .email(request.getEmail())
                            .password(passwordEncoder.encode(request.getPassword()))
                            .username(request.getUsername())
                            .provider("local")
                            .isVerified(true)
                            .build();
                    userRepository.saveAndFlush(newUser);
                }
        );
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Users user = userRepository.findByEmailAndStatus(request.getEmail(), "ACTIVE")
                .orElseThrow(() -> new IllegalArgumentException("이메일을 찾을 수 없거나 비활성화된 계정입니다."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        return createAndSaveTokens(user);
    }

    static final int USERNAME_MAX_LENGTH = 50;
    static final String DEFAULT_GOOGLE_USERNAME = "구글 사용자";

    /**
     * 소셜 로그인 (카카오·구글). 계정은 로그인 수단(provider)과 그 서비스의 사용자 ID로 구분한다.
     * 같은 이메일이라도 카카오 계정과 구글 계정은 별개 계정이다.
     *
     * 외부 호출(카카오 API, 구글 공개키)은 트랜잭션 밖에서 하고, DB 작업만 트랜잭션으로 묶는다.
     * 트랜잭션이 열려 있으면 DB 커넥션을 잡고 있으므로, 외부 서버가 느릴 때(최대 15초)
     * 커넥션 풀(3개)이 바닥나 다른 API까지 멈추는 것을 막기 위해서다.
     * (NOT_SUPPORTED: 클래스에 붙은 readOnly 트랜잭션도 열지 않는다)
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoginResponse socialLogin(SocialLoginRequest request) {
        SocialProfile profile;
        if ("kakao".equalsIgnoreCase(request.getProvider())) {
            KakaoApiService.KakaoUserInfo kakao = kakaoApiService.getUserInfo(request.getAccessToken());
            profile = new SocialProfile("kakao", kakao.getId(), kakao.getEmail(), kakao.getNickname());
        } else if ("google".equalsIgnoreCase(request.getProvider())) {
            GoogleIdTokenVerifier.GoogleUserInfo google = googleIdTokenVerifier.verify(request.getIdToken());
            profile = new SocialProfile("google", google.id(), google.email(), googleUsername(google));
        } else {
            throw new IllegalArgumentException("지원하지 않는 소셜 로그인입니다.");
        }

        // 같은 클래스 안의 @Transactional 메서드를 직접 부르면 프록시를 거치지 않아 적용되지 않으므로 TransactionTemplate을 쓴다
        return transactionTemplate.execute(status -> findOrCreateUserAndLogin(profile));
    }

    /** 로그인 수단에서 받은 사용자 정보. */
    private record SocialProfile(String provider, String providerId, String email, String username) {}

    /** 구글 이름 → 이메일 앞부분 → 기본값 순으로 쓰고, DB 길이(50자)에 맞춰 자른다. */
    static String googleUsername(GoogleIdTokenVerifier.GoogleUserInfo google) {
        String name = google.name();
        if (!StringUtils.hasText(name) && StringUtils.hasText(google.email())) {
            name = google.email().substring(0, google.email().indexOf('@') < 0 ? google.email().length() : google.email().indexOf('@'));
        }
        if (!StringUtils.hasText(name)) {
            return DEFAULT_GOOGLE_USERNAME;
        }
        name = name.trim();
        if (name.codePointCount(0, name.length()) > USERNAME_MAX_LENGTH) {
            name = name.substring(0, name.offsetByCodePoints(0, USERNAME_MAX_LENGTH));
        }
        return name;
    }

    // socialLogin의 TransactionTemplate 안(쓰기 트랜잭션)에서 실행된다.
    private LoginResponse findOrCreateUserAndLogin(SocialProfile profile) {
        Users user = userRepository.findByProviderAndProviderId(profile.provider(), profile.providerId())
                .map(existingUser -> {
                    if ("WITHDRAWN".equals(existingUser.getStatus())) {
                        existingUser.activate();
                    }
                    // 로그인 수단에서 받아온 최신 정보로 업데이트
                    existingUser.updateEmail(profile.email());
                    existingUser.updateUsername(profile.username());
                    return existingUser;
                })
                .orElseGet(() -> {
                    Users newUser = Users.builder()
                            .userId(UUID.randomUUID())
                            .username(profile.username())
                            .email(profile.email())
                            .provider(profile.provider())
                            .providerId(profile.providerId())
                            .isVerified(true)
                            .build();
                    return userRepository.saveAndFlush(newUser);
                });

        return createAndSaveTokens(user);
    }


    private LoginResponse createAndSaveTokens(Users user) {
        String userIdStr = user.getUserId().toString();
        String accessToken = tokenProvider.createToken(userIdStr, "USER");
        String refreshTokenValue = tokenProvider.createRefreshToken(userIdStr);

        saveRefreshToken(user.getUserId(), refreshTokenValue);

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .userId(user.getUserId())
                .username(user.getUsername())
                .email(user.getEmail()) // email 정보 추가
                .build();
    }

    @Transactional
    public void saveRefreshToken(UUID userId, String tokenValue) {
        Long expiration = tokenProvider.getRefreshTokenExpirationSeconds();
        RefreshToken refreshToken = refreshTokenRepository.findById(userId)
                .orElse(new RefreshToken(userId, tokenValue, expiration));

        refreshToken.updateTokenValue(tokenValue, expiration);
        refreshTokenRepository.save(refreshToken);
    }

    @Transactional
    public TokenRefreshResponse refreshAccessToken(String refreshTokenValue) {
        // 리프레시 토큰 검증 실패는 모두 401로 응답한다 (클라이언트는 다시 로그인)
        UUID userId;
        try {
            // validateToken은 형식 오류·서명 불일치·만료 시 예외를 던지고, 그 밖의 실패는 false를 반환한다
            if (!StringUtils.hasText(refreshTokenValue) || !tokenProvider.validateToken(refreshTokenValue)) {
                throw new InvalidRefreshTokenException("유효하지 않거나 만료된 Refresh Token입니다.");
            }
            userId = UUID.fromString(tokenProvider.getSubject(refreshTokenValue));
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidRefreshTokenException("유효하지 않거나 만료된 Refresh Token입니다.");
        }

        RefreshToken storedToken = refreshTokenRepository.findById(userId)
                .orElseThrow(() -> new InvalidRefreshTokenException("등록되지 않은 Refresh Token입니다."));

        if (!storedToken.getRefreshToken().equals(refreshTokenValue)) {
            refreshTokenRepository.deleteById(userId);
            throw new InvalidRefreshTokenException("토큰 값이 일치하지 않습니다. (탈취 의심)");
        }

        String newAccessToken = tokenProvider.createToken(userId.toString(), "USER");
        String newRefreshToken = tokenProvider.createRefreshToken(userId.toString());

        saveRefreshToken(userId, newRefreshToken);

        return TokenRefreshResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .build();
    }

    @Transactional
    public void logout(String accessTokenValue) {
        if (StringUtils.hasText(accessTokenValue)) {
            try {
                Long remainingTime = tokenProvider.getRemainingExpirationTime(accessTokenValue);
                if (remainingTime > 0) {
                    String userId = tokenProvider.getSubject(accessTokenValue);
                    redisTemplate.opsForValue().set("blacklist:" + accessTokenValue, userId, remainingTime, TimeUnit.MILLISECONDS);
                    // Refresh Token도 지워, 로그아웃한 뒤에는 새 토큰을 발급받을 수 없게 한다
                    refreshTokenRepository.deleteById(UUID.fromString(userId));
                }
            } catch (Exception e) {
                // 토큰이 만료되었거나 유효하지 않은 경우 예외가 발생할 수 있습니다.
            }
        }
    }

    /**
     * 회원 탈퇴. 사용자와 그 사용자가 만든 팀·선수·포메이션을 모두 삭제한다 (다시 가입하면 처음부터 시작).
     * socialLogin과 같은 방식으로, 카카오 연결 끊기는 트랜잭션 밖에서 하고 DB 작업만 트랜잭션으로 묶는다.
     * (같은 클래스의 @Transactional 메서드를 직접 부르면 적용되지 않으므로 TransactionTemplate을 쓴다)
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void withdraw(UUID userId, String password) {
        String providerId = transactionTemplate.execute(status -> prepareWithdrawal(userId, password));

        if (providerId != null) {
            kakaoApiService.unlinkUserWithAdminKey(providerId);
        }

        transactionTemplate.executeWithoutResult(status -> completeWithdrawal(userId));
    }

    @Transactional(readOnly = true)
    public String prepareWithdrawal(UUID userId, String password) {
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        if ("kakao".equals(user.getProvider())) {
            return user.getProviderId();
        } else {
            if (user.getPassword() != null && !passwordEncoder.matches(password, user.getPassword())) {
                throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
            }
            return null;
        }
    }

    @Transactional
    public void completeWithdrawal(UUID userId) {
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        refreshTokenRepository.deleteById(userId);
        // 팀(owner_id)·포메이션(user_id)과 그 아래 선수·배치·심판 정보는 DB의 ON DELETE CASCADE로 함께 삭제된다
        userRepository.delete(user);
    }

    public Users findById(UUID userId) {
        return userRepository.findActiveById(userId)
                .orElseThrow(() -> new IllegalArgumentException("활성화된 사용자를 찾을 수 없습니다: " + userId));
    }
}
