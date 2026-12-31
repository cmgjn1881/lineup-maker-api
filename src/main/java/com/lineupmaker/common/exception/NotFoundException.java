package com.lineupmaker.common.exception;

/**
 * 요청한 리소스(팀·포메이션·선수·사용자)가 없을 때 던진다. GlobalExceptionHandler가 404로 응답한다.
 * 요청 본문 안의 ID가 틀린 경우(예: 포메이션 배치의 선수 ID)는 입력 오류라 IllegalArgumentException(400)을 쓴다.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
