package com.lineupmaker.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

/** 상태 코드는 메시지 문구가 아니라 예외 종류로 정한다. 웹·앱이 message를 그대로 보여 주므로 문구는 바꾸지 않는다. */
class StatusCodeHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void 없는_리소스는_404() {
        ResponseEntity<ErrorResponse> response = handler.handleNotFoundException(
                new NotFoundException("존재하지 않는 포메이션 ID입니다: 9"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().status()).isEqualTo(404);
        assertThat(response.getBody().message()).isEqualTo("존재하지 않는 포메이션 ID입니다: 9");
    }

    @Test
    void 권한_없음은_403이고_메시지에_다른_문구를_붙이지_않는다() {
        ResponseEntity<ErrorResponse> response = handler.handleAccessDeniedException(
                new AccessDeniedException("이 포메이션을 수정할 권한이 없습니다."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().message()).isEqualTo("이 포메이션을 수정할 권한이 없습니다.");
    }

    @Test
    void 입력_오류는_문구와_상관없이_400() {
        // 예전에는 "찾을 수 없습니다"가 들어 있으면 404로 응답했다
        ResponseEntity<ErrorResponse> response = handler.handleIllegalArgumentException(
                new IllegalArgumentException("선수를 찾을 수 없습니다"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
