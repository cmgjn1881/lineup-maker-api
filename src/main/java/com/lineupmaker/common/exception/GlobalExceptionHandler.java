package com.lineupmaker.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

record ErrorResponse(int status, String message) {}

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        // 남의 리소스 요청. 서버 오류가 아니므로 스택 트레이스 없이 경고로 남긴다.
        // 웹·앱이 message를 그대로 보여 주므로 앞에 다른 문구를 붙이지 않는다
        log.warn("Access Denied: {}", ex.getMessage());
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** 없는 팀·포메이션·선수·사용자. */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFoundException(NotFoundException ex) {
        log.warn("Not Found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRefreshTokenException(InvalidRefreshTokenException ex) {
        // 만료·로그아웃 등 정상적인 상황에서도 생기므로 스택 트레이스 없이 경고로만 남긴다
        log.warn("Invalid Refresh Token: {}", ex.getMessage());
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    /**
     * 외부 API(카카오) 장애. 사용자 잘못이 아니므로 503으로 응답해 잠시 후 다시 시도하도록 안내한다.
     */
    @ExceptionHandler(ExternalApiUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleExternalApiUnavailableException(ExternalApiUnavailableException ex) {
        log.warn("External API Unavailable: {}", ex.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        // 대부분 입력 오류(등번호 중복, 이름 누락 등)라 경고 한 줄로 남긴다.
        // 코드 버그로 생긴 경우를 추적할 수 있도록 스택 트레이스는 debug 레벨로 남긴다.
        log.warn("Illegal Argument: {}", ex.getMessage());
        log.debug("Illegal Argument stack trace", ex);

        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * 경로·쿼리 값의 타입이 맞지 않을 때 (예: ?ids=abc, /api/formation/abc).
     * 클라이언트 입력 오류이므로 500 대신 400으로 응답한다.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        log.warn("Type Mismatch: {}={}", ex.getName(), ex.getValue());
        return error(HttpStatus.BAD_REQUEST, "요청 값의 형식이 올바르지 않습니다: " + ex.getName());
    }

    /**
     * 요청 본문(JSON)을 읽을 수 없을 때: 형식이 깨졌거나({"name": ,}), 값의 타입이 맞지 않거나("backNumber": "abc"),
     * 본문이 필요한데 비어 있을 때. 클라이언트 입력 오류이므로 500 대신 400으로 응답한다.
     * 파싱 오류 메시지에는 내부 클래스 이름이 들어 있어 응답에는 넣지 않고 로그에만 남긴다.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        log.warn("Unreadable Request Body: {}", ex.getMostSpecificCause().getMessage());
        return error(HttpStatus.BAD_REQUEST, "요청 본문의 형식이 올바르지 않습니다.");
    }

    /**
     * 지원하지 않는 HTTP 메서드 (예: PATCH /api/formation/1). 봇이나 잘못된 요청이라 500 대신 405로 응답하고,
     * 쓸 수 있는 메서드를 Allow 헤더로 알려 준다.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException ex) {
        log.warn("Method Not Allowed: {}", ex.getMethod());
        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .allow(ex.getSupportedHttpMethods() != null
                        ? ex.getSupportedHttpMethods().toArray(new HttpMethod[0]) : new HttpMethod[0])
                .body(new ErrorResponse(HttpStatus.METHOD_NOT_ALLOWED.value(), "지원하지 않는 요청 방식입니다: " + ex.getMethod()));
    }

    /** 지원하지 않는 Content-Type (예: JSON API에 text/plain으로 보냄). 500 대신 415로 응답한다. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex) {
        log.warn("Unsupported Media Type: {}", ex.getContentType());
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 Content-Type입니다. application/json으로 보내 주세요.");
    }

    /** 필수 쿼리 파라미터가 빠졌을 때 (예: teamId 없이 목록 조회). 500 대신 400으로 응답한다. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(MissingServletRequestParameterException ex) {
        log.warn("Missing Parameter: {}", ex.getParameterName());
        return error(HttpStatus.BAD_REQUEST, "필수 요청 값이 없습니다: " + ex.getParameterName());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException ex) {
        // 개수 제한 초과 등 요청을 처리할 수 없는 상태. 경고 한 줄로 남기고 스택 트레이스는 debug 레벨로 남긴다
        log.warn("Illegal State: {}", ex.getMessage());
        log.debug("Illegal State stack trace", ex);
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * 없는 경로 요청 (Spring Boot 3.2부터 NoResourceFoundException으로 들어온다).
     * 브라우저의 /favicon.ico 자동 요청이나 봇의 경로 탐색이 대부분이라 서버 오류가 아니므로,
     * 500 대신 404로 응답하고 스택 트레이스 없이 debug 로그만 남긴다.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(NoResourceFoundException ex) {
        log.debug("Not Found: /{}", ex.getResourcePath());
        return error(HttpStatus.NOT_FOUND, "요청한 경로를 찾을 수 없습니다.");
    }

    // 모든 나머지 예외를 처리하는 핸들러
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAllUncaughtException(Exception ex) {
        // 예상하지 못한 서버 오류만 ERROR와 스택 트레이스로 남긴다
        log.error("Uncaught Exception: {}", ex.getMessage(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");
    }

    /** 모든 오류 응답은 {status, message} 형태다. */
    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message));
    }
}
