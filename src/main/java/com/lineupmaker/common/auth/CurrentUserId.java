package com.lineupmaker.common.auth;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 로그인한 사용자의 ID(UUID)를 컨트롤러 파라미터로 받는다.
 * JwtTokenProvider가 Access Token의 subject(사용자 ID)를 UserDetails의 username으로 넣어 두므로, 그 값을 UUID로 바꾼다.
 * Swagger 문서에는 나오지 않는다.
 *
 * <pre>{@code
 * public ResponseEntity<...> getMyTeams(@CurrentUserId UUID userId) { ... }
 * }</pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "T(java.util.UUID).fromString(username)")
@Parameter(hidden = true)
public @interface CurrentUserId {
}
