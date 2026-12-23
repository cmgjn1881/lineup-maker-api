package com.lineupmaker.common.exception;

/**
 * 외부 API(카카오 등)가 응답하지 않거나 서버 오류를 낼 때 던진다. 503으로 응답한다.
 * 사용자의 입력이 잘못된 경우(400)와 구분해서, 잠시 후 다시 시도하도록 안내하기 위해 쓴다.
 */
public class ExternalApiUnavailableException extends RuntimeException {

    public ExternalApiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
