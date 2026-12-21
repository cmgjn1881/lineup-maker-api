package com.lineupmaker.player.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlayerBackNumberValidationTest {

    @Test
    void acceptsBackNumbersWithinRange() {
        assertThatCode(() -> PlayerService.validateBackNumber(1)).doesNotThrowAnyException();
        assertThatCode(() -> PlayerService.validateBackNumber(99)).doesNotThrowAnyException();
    }

    @Test
    void rejectsBackNumbersOutOfRangeAsBadRequest() {
        // IllegalArgumentException은 GlobalExceptionHandler가 400으로 응답한다
        assertThatThrownBy(() -> PlayerService.validateBackNumber(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("등번호는 1~99 사이여야 합니다.");
        assertThatThrownBy(() -> PlayerService.validateBackNumber(100))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlayerService.validateBackNumber(-5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingBackNumber() {
        assertThatThrownBy(() -> PlayerService.validateBackNumber(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("등번호를 입력해 주세요.");
    }
}
