package com.lineupmaker.user.jwt;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();

        // 토큰 검증이 필요 없는 경로를 지정합니다.
        // [비활성화] 이메일 회원가입/로그인은 막아 둔다 (카카오 로그인만 허용). AuthController 참고.
        return // path.startsWith("/api/auth/signup") ||
                // path.startsWith("/api/auth/login") ||
                path.startsWith("/api/auth/refresh") ||
                path.startsWith("/api/auth/logout") ||
                path.startsWith("/api/auth/token/exchange") ||
                // ✨ [수정] Swagger UI 관련 경로들을 JWT 필터에서 제외
                path.startsWith("/v3/api-docs") ||
                path.startsWith("/swagger-resources") ||
                path.equals("/swagger-ui.html") ||
                path.startsWith("/swagger-ui/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String jwt = jwtTokenProvider.resolveToken(request);

        // 서명 검증은 한 번만 하고, 얻은 Claims를 아래에서 그대로 쓴다
        Claims claims = StringUtils.hasText(jwt) ? jwtTokenProvider.validateAndGetClaims(jwt) : null;

        if (claims != null) {
            if (redisTemplate.hasKey("blacklist:" + jwt)) {
                writeUnauthorized(response, "인증 실패: 무효화된 토큰입니다.");
                return;
            }

            try {
                String tokenType = claims.get("token_type", String.class);

                if (!"access".equals(tokenType)) {
                    writeUnauthorized(response, "인증 실패: Access Token만 사용할 수 있습니다.");
                    return;
                }

                Authentication authentication = jwtTokenProvider.getAuthentication(claims, jwt);
                SecurityContextHolder.getContext().setAuthentication(authentication);

            } catch (Exception e) {
                writeUnauthorized(response, "인증 실패: 토큰 구조가 유효하지 않습니다.");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 401 응답에 메시지를 쓴다. 인코딩을 지정하지 않으면 기본값(ISO-8859-1)으로 쓰여 한글이 깨지므로 UTF-8로 지정한다.
     */
    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(message);
    }
}
