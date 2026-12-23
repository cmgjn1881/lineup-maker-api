package com.lineupmaker.team.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TeamLimitTest {

    @Test
    void limitIsTwoTeamsPerUser() {
        assertThat(TeamService.MAX_TEAMS_PER_USER).isEqualTo(2);
    }

    @Test
    void allowsCreatingUntilLimit() {
        assertThatCode(() -> TeamService.checkTeamLimit(0)).doesNotThrowAnyException();
        assertThatCode(() -> TeamService.checkTeamLimit(1)).doesNotThrowAnyException();
    }

    @Test
    void blocksCreatingAtLimit() {
        // IllegalStateException은 GlobalExceptionHandler가 400으로 응답한다
        assertThatThrownBy(() -> TeamService.checkTeamLimit(2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("팀은 최대 2개까지 생성할 수 있습니다.");
    }

    @Test
    void tellsCurrentCountToUsersOverNewLimit() {
        // 제한이 3개였을 때 이미 3개를 만든 사용자
        assertThatThrownBy(() -> TeamService.checkTeamLimit(3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("팀은 최대 2개까지 생성할 수 있습니다. (현재 3개 보유 중)");
    }
}
