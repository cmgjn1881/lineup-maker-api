package com.lineupmaker.player.service;

import com.lineupmaker.common.exception.NotFoundException;
import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 선수 목록은 팀 주인만 조회할 수 있다. */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({PlayerService.class, TeamAccess.class})
class PlayerListAccessTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private PlayerService playerService;

    @Test
    void ownerSeesPlayersButOthersAreDenied() {
        Users owner = em.persist(Users.builder().username("owner").build());
        Users stranger = em.persist(Users.builder().username("stranger").build());
        Team team = em.persist(Team.builder().owner(owner).name("FC 테스트").build());
        em.persist(Player.builder().team(team).name("가").position("GK").backNumber(1).build());
        em.flush();
        em.clear();

        assertThat(playerService.getPlayersByTeamId(team.getTeamId(), owner.getUserId())).hasSize(1);

        assertThatThrownBy(() -> playerService.getPlayersByTeamId(team.getTeamId(), stranger.getUserId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> playerService.getPlayersByTeamId(999_999L, owner.getUserId()))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("존재하지 않는 팀 ID입니다: 999999");
    }

    @Test
    void teamWithoutPlayersIsEmptyForOwnerAndDeniedForOthers() {
        // 선수가 없으면 권한 조건을 넣은 조회가 비므로, 팀을 따로 확인해 빈 목록과 403을 가린다
        Users owner = em.persist(Users.builder().username("owner").build());
        Users stranger = em.persist(Users.builder().username("stranger").build());
        Team team = em.persist(Team.builder().owner(owner).name("FC 빈 팀").build());
        em.flush();
        em.clear();

        assertThat(playerService.getPlayersByTeamId(team.getTeamId(), owner.getUserId())).isEmpty();
        assertThatThrownBy(() -> playerService.getPlayersByTeamId(team.getTeamId(), stranger.getUserId()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
