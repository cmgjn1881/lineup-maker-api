package com.lineupmaker.team.service;

import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.service.FormationService;
import com.lineupmaker.player.dto.PlayerCreateRequest;
import com.lineupmaker.player.dto.PlayerUpdateRequest;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.service.PlayerService;
import com.lineupmaker.team.dto.TeamUpdateRequest;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 팀 권한(TeamAccess): 팀·선수·포메이션의 모든 작업은 팀 주인만 할 수 있다.
 * 남의 팀에 대한 요청은 작업마다 정해진 예외·메시지로 거절되고 아무것도 바뀌지 않는다.
 * 권한 규칙을 바꿀 때(예: 팀 공유) 빠진 곳이 없는지 확인하는 기준이다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({TeamService.class, PlayerService.class, FormationService.class, TeamAccess.class})
class TeamAccessTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamService teamService;
    @Autowired private PlayerService playerService;
    @Autowired private FormationService formationService;

    private UUID owner;
    private UUID stranger;
    private Long teamId;
    private Long playerId;
    private Long formationId;

    @BeforeEach
    void setUp() {
        Users ownerUser = em.persist(Users.builder().username("주인").build());
        owner = ownerUser.getUserId();
        stranger = em.persist(Users.builder().username("남").build()).getUserId();
        Team team = em.persist(Team.builder().owner(ownerUser).name("FC 주인").build());
        teamId = team.getTeamId();
        playerId = em.persist(Player.builder().team(team).name("가").position("GK").backNumber(1).build()).getPlayerId();
        Formation formation = Formation.builder().user(ownerUser).team(team).name("1차전").build();
        formation.updateMatchInfo(Instant.now().plus(1, ChronoUnit.DAYS), null, null, false);
        formationId = em.persist(formation).getFormationId();
        em.flush();
        em.clear();
    }

    @Test
    void ownerCanViewTeamPlayersAndFormations() {
        assertThat(playerService.getPlayersByTeamId(teamId, owner)).hasSize(1);
        assertThat(formationService.getFormationDetails(formationId, owner).getName()).isEqualTo("1차전");
        assertThat(formationService.getFormationPage(owner, teamId, null, 0, 10).getTotalElements()).isEqualTo(1);
        assertThat(formationService.getUpcomingFormation(owner)).isPresent();
    }

    @Test
    void strangerCannotManageTeam() {
        TeamUpdateRequest rename = new TeamUpdateRequest();
        rename.setNewName("뺏은 팀");

        assertThatThrownBy(() -> teamService.updateTeam(teamId, rename, stranger))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("팀을 수정할 권한이 없습니다. (소유자만 가능)");
        assertThatThrownBy(() -> teamService.deleteTeam(teamId, stranger))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("팀을 수정할 권한이 없습니다. (소유자만 가능)");

        em.clear();
        assertThat(em.find(Team.class, teamId).getName()).isEqualTo("FC 주인");
    }

    @Test
    void strangerCannotViewOrEditPlayers() {
        PlayerCreateRequest create = new PlayerCreateRequest();
        create.setName("침입자");
        create.setPosition("FW");
        create.setBackNumber(9);
        PlayerUpdateRequest update = new PlayerUpdateRequest();
        update.setName("바꾼 이름");

        assertThatThrownBy(() -> playerService.getPlayersByTeamId(teamId, stranger))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> playerService.createPlayer(teamId, create, stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이 팀에 선수를 추가할 권한이 없습니다. (팀 소유자만 가능)");
        assertThatThrownBy(() -> playerService.updatePlayer(playerId, update, stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이 선수를 수정할 권한이 없습니다. (팀 소유자만 가능)");
        assertThatThrownBy(() -> playerService.deletePlayers(teamId, List.of(playerId), stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("존재하지 않거나 삭제할 권한이 없는 선수가 있습니다");

        em.clear();
        assertThat(playerService.getPlayersByTeamId(teamId, owner))
                .extracting(Player::getName).containsExactly("가");
    }

    @Test
    void strangerCannotViewOrEditFormations() {
        FormationCreateRequest create = new FormationCreateRequest();
        create.setTeamId(teamId);
        create.setName("남이 만든 라인업");
        FormationCreateRequest update = new FormationCreateRequest();
        update.setName("바꾼 이름");

        assertThatThrownBy(() -> formationService.createFormation(create, stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이 팀에 대한 포메이션을 생성할 권한이 없습니다.");
        assertThatThrownBy(() -> formationService.getFormationDetails(formationId, stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이 포메이션을 조회할 권한이 없습니다.");
        assertThatThrownBy(() -> formationService.updateFormation(formationId, update, stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("이 포메이션을 수정할 권한이 없습니다.");
        assertThatThrownBy(() -> formationService.deleteFormations(List.of(formationId), stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("존재하지 않거나 삭제할 권한이 없는 포메이션이 있습니다");

        // 목록·다가오는 경기에는 남의 팀 포메이션이 나오지 않는다
        assertThat(formationService.getFormationPage(stranger, teamId, null, 0, 10).getContent()).isEmpty();
        assertThat(formationService.getFormationsByOwner(stranger, teamId, null)).isEmpty();
        assertThat(formationService.getUpcomingFormation(stranger)).isEmpty();

        em.clear();
        assertThat(formationService.getFormationDetails(formationId, owner).getName()).isEqualTo("1차전");
    }
}
