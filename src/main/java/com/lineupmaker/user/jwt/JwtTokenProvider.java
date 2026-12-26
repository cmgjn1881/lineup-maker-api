package com.lineupmaker.user.jwt;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.security.Key;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;

@Component
@Slf4j
public class JwtTokenProvider {

    private final Key key;
    // 파서는 스레드 안전하므로 한 번 만들어 재사용한다 (요청마다 새로 만들지 않음)
    private final JwtParser parser;
    private final long tokenValidityInMilliseconds;
    private final long refreshTokenValidityInSeconds;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secretKey,
            @Value("${jwt.expiration}") long tokenValidityInSeconds,
            @Value("${jwt.refresh-expiration}") long refreshTokenValidityInSeconds) {

        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.parser = Jwts.parser()
                .verifyWith((SecretKey) this.key)
                .build();
        this.tokenValidityInMilliseconds = tokenValidityInSeconds * 1000;
        this.refreshTokenValidityInSeconds = refreshTokenValidityInSeconds;
    }

    private Jws<Claims> parseToken(String token) {
        return parser.parseSignedClaims(token);
    }

    public Claims getAllClaims(String token) {
        try {
            return parseToken(token).getPayload();
        } catch (ExpiredJwtException e) {
            return e.getClaims();
        } catch (Exception e) {
            throw new JwtException("토큰 파싱 중 오류 발생: " + e.getMessage());
        }
    }

    public String getSubject(String token) {
        return getAllClaims(token).getSubject();
    }

    public String createToken(String userId, String role) {
        long now = (new Date()).getTime();
        Date validity = new Date(now + this.tokenValidityInMilliseconds);

        return Jwts.builder()
                .subject(userId)
                .claim("role", role)
                .claim("token_type", "access")
                .signWith(this.key)
                .expiration(validity)
                .compact();
    }

    public String createRefreshToken(String userId) {
        long now = (new Date()).getTime();
        Date validity = new Date(now + this.refreshTokenValidityInSeconds * 1000);

        return Jwts.builder()
                .subject(userId)
                .expiration(validity)
                .signWith(this.key)
                .compact();
    }

    public Long getRemainingExpirationTime(String token) {
        try {
            Claims claims = getAllClaims(token);
            Date expiration = claims.getExpiration();
            long remaining = expiration.getTime() - new Date().getTime();
            return Math.max(0L, remaining);
        } catch (Exception e) {
            return 0L;
        }
    }

    public Long getRefreshTokenExpirationSeconds() {
        return this.refreshTokenValidityInSeconds;
    }

    public boolean validateToken(String token) {
        return validateAndGetClaims(token) != null;
    }

    /**
     * 토큰을 한 번만 검증하고 Claims를 돌려준다. 실패 처리는 validateToken과 같다.
     * 형식 오류·서명 불일치·만료는 예외를 던지고, 그 밖의 실패는 null을 반환한다.
     */
    public Claims validateAndGetClaims(String token) {
        try {
            return parseToken(token).getPayload();
        } catch (io.jsonwebtoken.security.SecurityException | MalformedJwtException e) {
            log.warn("Invalid JWT signature or format: {}", e.getMessage());
            throw e;
        } catch (ExpiredJwtException e) {
            // Access Token은 주기적으로 만료되는 게 정상이라(앱이 갱신한다) debug로만 남긴다
            log.debug("Expired JWT token: {}", e.getMessage());
            throw e;
        } catch (UnsupportedJwtException e) {
            log.warn("Unsupported JWT token: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.warn("JWT claims string is empty: {}", e.getMessage());
        }
        return null;
    }

    /** 이미 검증한 Claims로 Authentication을 만든다 (토큰을 다시 파싱하지 않음). */
    public Authentication getAuthentication(Claims claims, String token) {
        String role = claims.get("role", String.class);
        GrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role);
        Collection<? extends GrantedAuthority> authorities = Collections.singletonList(authority);

        UserDetails principal = new User(claims.getSubject(), "", authorities);

        return new UsernamePasswordAuthenticationToken(principal, token, authorities);
    }

    public String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
