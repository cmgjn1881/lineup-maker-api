package com.lineupmaker.common.exception;

/**
 * 리프레시 토큰으로 갱신할 수 없을 때(형식 오류, 서명 불일치, 만료, 미등록, 저장값 불일치) 던진다.
 * GlobalExceptionHandler가 401로 응답하며, 클라이언트는 다시 로그인해야 한다.
 */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
