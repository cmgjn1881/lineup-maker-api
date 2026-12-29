package com.lineupmaker.formation.service;

import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 홈의 "다가오는 경기": 내 모든 팀에서 경기 일시가 현재 시각 이후인 것 중 가장 빠른 것.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({FormationService.class, TeamAccess.class})
class UpcomingFormationTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Autowired
    private TestEntityManager em;

    @Autowired
    private FormationService formationService;

    private Users me;
    private Team teamA;
    private Team teamB;
    private Users other;
    private Team othersTeam;

    @BeforeEach
    void setUp() {
        me = em.persist(Users.builder().username("me").build());
        teamA = em.persist(Team.builder().owner(me).name("A팀").build());
        teamB = em.persist(Team.builder().owner(me).name("B팀").build());
        other = em.persist(Users.builder().username("other").build());
        othersTeam = em.persist(Team.builder().owner(other).name("남의 팀").build());
    }

    private Formation formation(Users user, Team team, String name, Instant matchAt) {
        Formation f = Formation.builder().user(user).team(team).name(name).build();
        f.updateMatchInfo(matchAt, null, null, false);
        return em.persist(f);
    }

    private Optional<Formation> upcoming(UUID ownerId) {
        em.flush();
        em.clear();
        return formationService.getUpcomingFormation(ownerId, NOW);
    }

    @Test
    void picksEarliestMatchAcrossAllMyTeams() {
        formation(me, teamA, "A 다음 주", NOW.plus(Duration.ofDays(7)));
        formation(me, teamB, "B 내일", NOW.plus(Duration.ofDays(1)));
        formation(other, othersTeam, "남의 경기 1시간 뒤", NOW.plus(Duration.ofHours(1)));

        Formation result = upcoming(me.getUserId()).orElseThrow();
        assertThat(result.getName()).isEqualTo("B 내일");
        assertThat(result.getTeam().getName()).isEqualTo("B팀"); // 팀을 함께 가져온다 (세션 밖에서도 읽힘)
    }

    @Test
    void includesMatchStartingSoonButNotOneAlreadyStarted() {
        formation(me, teamA, "진행 중 (1분 전 시작)", NOW.minus(Duration.ofMinutes(1)));
        formation(me, teamA, "10분 뒤", NOW.plus(Duration.ofMinutes(10)));
        formation(me, teamA, "내일", NOW.plus(Duration.ofDays(1)));

        assertThat(upcoming(me.getUserId())).map(Formation::getName).contains("10분 뒤");
    }

    @Test
    void matchStartingExactlyNowIsStillUpcoming() {
        formation(me, teamA, "지금 시작", NOW);
        formation(me, teamA, "내일", NOW.plus(Duration.ofDays(1)));

        assertThat(upcoming(me.getUserId())).map(Formation::getName).contains("지금 시작");
    }

    @Test
    void emptyWhenNoUpcomingMatch() {
        formation(me, teamA, "일정 없음", null);
        formation(me, teamA, "지난 경기", NOW.minus(Duration.ofDays(1)));
        formation(me, teamA, "진행 중 (1분 전 시작)", NOW.minus(Duration.ofMinutes(1)));
        formation(other, othersTeam, "남의 경기", NOW.plus(Duration.ofDays(1)));

        assertThat(upcoming(me.getUserId())).isEmpty();
    }
}
