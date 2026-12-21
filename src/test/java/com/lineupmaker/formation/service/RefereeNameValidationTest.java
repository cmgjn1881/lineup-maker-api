package com.lineupmaker.formation.service;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefereeNameValidationTest {

    @Test
    void acceptsNamesUpToFiftyCharacters() {
        Map<Integer, String> referees = Map.of(1, "홍길동", 2, "가".repeat(50));

        assertThatCode(() -> FormationService.validateReferees(referees)).doesNotThrowAnyException();
    }

    @Test
    void rejectsNameLongerThanFiftyCharactersAsBadRequest() {
        // IllegalArgumentException은 GlobalExceptionHandler가 400으로 응답한다
        Map<Integer, String> referees = Map.of(1, "홍길동", 3, "가".repeat(51));

        assertThatThrownBy(() -> FormationService.validateReferees(referees))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("3쿼터 심판 이름은 50자 이하여야 합니다.");
    }

    @Test
    void countsCharactersLikePostgres() {
        // 이모지는 Java 문자열 길이로는 2지만 PostgreSQL VARCHAR에서는 1글자다
        Map<Integer, String> referees = Map.of(1, "😀".repeat(50));

        assertThatCode(() -> FormationService.validateReferees(referees)).doesNotThrowAnyException();
    }

    @Test
    void ignoresMissingOrBlankNames() {
        // 빈 이름은 저장하지 않으므로 검사하지 않는다
        Map<Integer, String> referees = new HashMap<>();
        referees.put(1, null);
        referees.put(2, "  ");

        assertThatCode(() -> FormationService.validateReferees(referees)).doesNotThrowAnyException();
        assertThatCode(() -> FormationService.validateReferees(null)).doesNotThrowAnyException();
    }
}
