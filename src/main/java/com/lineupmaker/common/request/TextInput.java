package com.lineupmaker.common.request;

import org.springframework.util.StringUtils;

/**
 * 이름 같은 글자 입력값 검사. DB 컬럼(NOT NULL, VARCHAR(n))에 걸려 500이 나기 전에 400으로 막는다.
 * 길이는 PostgreSQL VARCHAR처럼 글자(코드 포인트) 수로 센다.
 * 메시지 예: "선수 이름을 입력해 주세요.", "선수 이름은 50자 이하여야 합니다."
 */
public final class TextInput {

    private TextInput() {
    }

    /** 반드시 있어야 하는 값 (생성 시 이름 등). 비어 있거나 공백뿐이면 안 된다. */
    public static void require(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(label + objectParticle(label) + " 입력해 주세요.");
        }
        checkLength(value, label, maxLength);
    }

    /** 보내지 않아도 되는 값 (부분 수정). 보냈다면 비어 있으면 안 된다. */
    public static void requireIfPresent(String value, String label, int maxLength) {
        if (value != null) {
            require(value, label, maxLength);
        }
    }

    /** 비워도 되는 값 (경기 장소 등). 길이만 검사한다. */
    public static void checkLength(String value, String label, int maxLength) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(label + topicParticle(label) + " " + maxLength + "자 이하여야 합니다.");
        }
    }

    private static String objectParticle(String word) {
        return hasFinalConsonant(word) ? "을" : "를";
    }

    private static String topicParticle(String word) {
        return hasFinalConsonant(word) ? "은" : "는";
    }

    /** 마지막 글자에 받침이 있는지 (한글이 아니면 받침 없음으로 본다). */
    private static boolean hasFinalConsonant(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < '가' || last > '힣') {
            return false;
        }
        return (last - '가') % 28 != 0;
    }
}
