package com.lineupmaker.team.service;

import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** 내 팀 목록은 정렬 옵션 없이 항상 최근 만든 팀이 먼저 온다. */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({TeamService.class, TeamAccess.class})
class TeamListOrderTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamService teamService;

    @Test
    void newestTeamComesFirst() throws InterruptedException {
        Users me = em.persist(Users.builder().username("me").build());
        Users other = em.persist(Users.builder().username("other").build());
        em.persist(Team.builder().owner(me).name("B 먼저 만든 팀").build());
        em.flush();
        Thread.sleep(5);
        em.persist(Team.builder().owner(me).name("A 나중에 만든 팀").build());
        em.persist(Team.builder().owner(other).name("남의 팀").build());
        em.flush();
        em.clear();

        assertThat(teamService.getTeamsByOwner(me.getUserId()))
                .extracting(Team::getName).containsExactly("A 나중에 만든 팀", "B 먼저 만든 팀");
    }
}
