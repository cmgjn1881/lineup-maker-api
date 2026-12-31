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
        ErrorResponse response = new ErrorResponse(HttpStatus.FORBIDDEN.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(response);
    }

    /** 없는 팀·포메이션·선수·사용자. */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFoundException(NotFoundException ex) {
        log.warn("Not Found: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(HttpStatus.NOT_FOUND.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(response);
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRefreshTokenException(InvalidRefreshTokenException ex) {
        // 만료·로그아웃 등 정상적인 상황에서도 생기므로 스택 트레이스 없이 경고로만 남긴다
        log.warn("Invalid Refresh Token: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(HttpStatus.UNAUTHORIZED.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(response);
    }

    /**
     * 외부 API(카카오) 장애. 사용자 잘못이 아니므로 503으로 응답해 잠시 후 다시 시도하도록 안내한다.
     */
    @ExceptionHandler(ExternalApiUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleExternalApiUnavailableException(ExternalApiUnavailableException ex) {
        log.warn("External API Unavailable: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(HttpStatus.SERVICE_UNAVAILABLE.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        // 대부분 입력 오류(등번호 중복, 이름 누락 등)라 경고 한 줄로 남긴다.
        // 코드 버그로 생긴 경우를 추적할 수 있도록 스택 트레이스는 debug 레벨로 남긴다.
        log.warn("Illegal Argument: {}", ex.getMessage());
        log.debug("Illegal Argument stack trace", ex);

        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 경로·쿼리 값의 타입이 맞지 않을 때 (예: ?ids=abc, /api/formation/abc).
     * 클라이언트 입력 오류이므로 500 대신 400으로 응답한다.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        log.warn("Type Mismatch: {}={}", ex.getName(), ex.getValue());
        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(),
                "요청 값의 형식이 올바르지 않습니다: " + ex.getName());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 요청 본문(JSON)을 읽을 수 없을 때: 형식이 깨졌거나({"name": ,}), 값의 타입이 맞지 않거나("backNumber": "abc"),
     * 본문이 필요한데 비어 있을 때. 클라이언트 입력 오류이므로 500 대신 400으로 응답한다.
     * 파싱 오류 메시지에는 내부 클래스 이름이 들어 있어 응답에는 넣지 않고 로그에만 남긴다.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        log.warn("Unreadable Request Body: {}", ex.getMostSpecificCause().getMessage());
        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "요청 본문의 형식이 올바르지 않습니다.");
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 지원하지 않는 HTTP 메서드 (예: PATCH /api/formation/1). 봇이나 잘못된 요청이라 500 대신 405로 응답하고,
     * 쓸 수 있는 메서드를 Allow 헤더로 알려 준다.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException ex) {
        log.warn("Method Not Allowed: {}", ex.getMethod());
        ErrorResponse response = new ErrorResponse(HttpStatus.METHOD_NOT_ALLOWED.value(), "지원하지 않는 요청 방식입니다: " + ex.getMethod());
        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .allow(ex.getSupportedHttpMethods() != null
                        ? ex.getSupportedHttpMethods().toArray(new HttpMethod[0]) : new HttpMethod[0])
                .body(response);
    }

    /** 지원하지 않는 Content-Type (예: JSON API에 text/plain으로 보냄). 500 대신 415로 응답한다. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex) {
        log.warn("Unsupported Media Type: {}", ex.getContentType());
        ErrorResponse response = new ErrorResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                "지원하지 않는 Content-Type입니다. application/json으로 보내 주세요.");
        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(response);
    }

    /** 필수 쿼리 파라미터가 빠졌을 때 (예: teamId 없이 목록 조회). 500 대신 400으로 응답한다. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(MissingServletRequestParameterException ex) {
        log.warn("Missing Parameter: {}", ex.getParameterName());
        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(),
                "필수 요청 값이 없습니다: " + ex.getParameterName());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException ex) {
        // 개수 제한 초과 등 요청을 처리할 수 없는 상태. 경고 한 줄로 남기고 스택 트레이스는 debug 레벨로 남긴다
        log.warn("Illegal State: {}", ex.getMessage());
        log.debug("Illegal State stack trace", ex);
        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 없는 경로 요청 (Spring Boot 3.2부터 NoResourceFoundException으로 들어온다).
     * 브라우저의 /favicon.ico 자동 요청이나 봇의 경로 탐색이 대부분이라 서버 오류가 아니므로,
     * 500 대신 404로 응답하고 스택 트레이스 없이 debug 로그만 남긴다.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(NoResourceFoundException ex) {
        log.debug("Not Found: /{}", ex.getResourcePath());
        ErrorResponse response = new ErrorResponse(HttpStatus.NOT_FOUND.value(), "요청한 경로를 찾을 수 없습니다.");
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(response);
    }

    // 모든 나머지 예외를 처리하는 핸들러
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAllUncaughtException(Exception ex) {
        // 예상하지 못한 서버 오류만 ERROR와 스택 트레이스로 남긴다
        log.error("Uncaught Exception: {}", ex.getMessage(), ex);
        ErrorResponse response = new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), "서버 내부 오류가 발생했습니다.");
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }
}
