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
                path.startsWith("//api/auth/refresh") ||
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

        if (StringUtils.hasText(jwt) && jwtTokenProvider.validateToken(jwt)) {
            if (redisTemplate.hasKey("blacklist:" + jwt)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("인증 실패: 무효화된 토큰입니다.");
                return;
            }

            try {
                Claims claims = jwtTokenProvider.getAllClaims(jwt);
                String tokenType = claims.get("token_type", String.class);

                if (!"access".equals(tokenType)) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.getWriter().write("인증 실패: Access Token만 사용할 수 있습니다.");
                    return;
                }

                Authentication authentication = jwtTokenProvider.getAuthentication(jwt);
                SecurityContextHolder.getContext().setAuthentication(authentication);

            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("인증 실패: 토큰 구조가 유효하지 않습니다.");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
