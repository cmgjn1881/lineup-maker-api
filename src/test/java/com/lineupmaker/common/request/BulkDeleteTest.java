package com.lineupmaker.common.request;

import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.entity.FormationPlayer;
import com.lineupmaker.formation.entity.FormationQuarterReferee;
import com.lineupmaker.formation.service.FormationService;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.service.PlayerService;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 포메이션·선수 일괄 삭제. ID가 하나든 여러 개든 같은 규칙으로 처리하고,
 * 하나라도 삭제할 수 없으면 아무것도 지우지 않는지 확인한다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({FormationService.class, PlayerService.class, TeamAccess.class})
class BulkDeleteTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private FormationService formationService;

    @Autowired
    private PlayerService playerService;

    private Users me;
    private Team myTeam;
    private Team mySecondTeam;
    private Player gk;
    private Player fw;
    private Formation a;
    private Formation b;
    private Formation c;
    private Formation othersFormation;

    @BeforeEach
    void setUp() {
        me = em.persist(Users.builder().username("me").build());
        Users other = em.persist(Users.builder().username("other").build());
        myTeam = em.persist(Team.builder().owner(me).name("내 팀").build());
        mySecondTeam = em.persist(Team.builder().owner(me).name("내 두번째 팀").build());
        Team othersTeam = em.persist(Team.builder().owner(other).name("남의 팀").build());

        gk = em.persist(Player.builder().team(myTeam).name("가").position("GK").backNumber(1).build());
        fw = em.persist(Player.builder().team(myTeam).name("나").position("FW").backNumber(9).build());

        a = em.persist(Formation.builder().user(me).team(myTeam).name("A").build());
        b = em.persist(Formation.builder().user(me).team(myTeam).name("B").build());
        c = em.persist(Formation.builder().user(me).team(myTeam).name("C").build());
        othersFormation = em.persist(Formation.builder().user(other).team(othersTeam).name("X").build());

        for (Formation f : List.of(a, b, c)) {
            em.persist(FormationPlayer.builder().formation(f).player(gk).quarter(1).coordX(500).coordY(920).build());
            em.persist(FormationPlayer.builder().formation(f).player(fw).quarter(1).coordX(500).coordY(150).build());
            em.persist(FormationQuarterReferee.builder().formation(f).quarter(1).refereeName("심판").build());
        }
        em.flush();
        em.clear();
    }

    @Test
    void deleteFormations_deletesSeveralWithPlacementsAndReferees() {
        formationService.deleteFormations(List.of(a.getFormationId(), b.getFormationId()), me.getUserId());
        em.flush();
        em.clear();

        assertThat(formationIds()).containsExactlyInAnyOrder(c.getFormationId(), othersFormation.getFormationId());
        assertThat(count("SELECT COUNT(fp) FROM FormationPlayer fp")).isEqualTo(2);
        assertThat(count("SELECT COUNT(r) FROM FormationQuarterReferee r")).isEqualTo(1);
    }

    @Test
    void deleteFormations_acceptsSingleIdAndDuplicates() {
        formationService.deleteFormations(List.of(a.getFormationId(), a.getFormationId()), me.getUserId());
        em.flush();
        em.clear();

        assertThat(formationIds()).doesNotContain(a.getFormationId()).hasSize(3);
    }

    @Test
    void deleteFormation_singleEndpointUsesSameRules() {
        formationService.deleteFormation(b.getFormationId(), me.getUserId());
        em.flush();
        em.clear();

        assertThat(formationIds()).doesNotContain(b.getFormationId()).hasSize(3);
        assertThatThrownBy(() -> formationService.deleteFormation(othersFormation.getFormationId(), me.getUserId()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deleteFormations_deletesNothingWhenAnyIdIsNotMine() {
        assertThatThrownBy(() -> formationService.deleteFormations(
                List.of(a.getFormationId(), othersFormation.getFormationId()), me.getUserId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("[" + othersFormation.getFormationId() + "]");

        assertThatThrownBy(() -> formationService.deleteFormations(
                List.of(a.getFormationId(), 999_999L), me.getUserId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("[999999]");

        em.clear();
        assertThat(formationIds()).hasSize(4);
        assertThat(count("SELECT COUNT(fp) FROM FormationPlayer fp")).isEqualTo(6);
    }

    @Test
    void deletePlayers_deletesSeveralWithPlacements() {
        playerService.deletePlayers(myTeam.getTeamId(), List.of(gk.getPlayerId(), fw.getPlayerId()), me.getUserId());
        em.flush();
        em.clear();

        assertThat(count("SELECT COUNT(p) FROM Player p")).isZero();
        assertThat(count("SELECT COUNT(fp) FROM FormationPlayer fp")).isZero();
        // 포메이션 자체는 남는다
        assertThat(formationIds()).hasSize(4);
    }

    @Test
    void deletePlayers_deletesNothingWhenTeamIdDoesNotMatch() {
        // 내 선수지만 다른 팀(내 두 번째 팀) 경로로 요청하면 거부한다
        assertThatThrownBy(() -> playerService.deletePlayers(
                mySecondTeam.getTeamId(), List.of(gk.getPlayerId()), me.getUserId()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> playerService.deletePlayer(
                mySecondTeam.getTeamId(), gk.getPlayerId(), me.getUserId()))
                .isInstanceOf(IllegalArgumentException.class);

        em.clear();
        assertThat(count("SELECT COUNT(p) FROM Player p")).isEqualTo(2);
        assertThat(count("SELECT COUNT(fp) FROM FormationPlayer fp")).isEqualTo(6);
    }

    @Test
    void normalize_ignoresBlankEntriesAndRejectsEmptyOrTooMany() {
        assertThatThrownBy(() -> DeleteIds.normalize(null)).hasMessage("삭제할 ID를 하나 이상 보내 주세요.");
        assertThatThrownBy(() -> DeleteIds.normalize(List.of())).hasMessage("삭제할 ID를 하나 이상 보내 주세요.");
        assertThatThrownBy(() -> DeleteIds.normalize(Arrays.asList((Long) null))).hasMessage("삭제할 ID를 하나 이상 보내 주세요.");
        // ?ids=1,2, 처럼 끝 쉼표로 생긴 빈 항목은 무시한다
        assertThat(DeleteIds.normalize(Arrays.asList(1L, 2L, null))).containsExactly(1L, 2L);

        List<Long> hundred = LongStream.rangeClosed(1, 100).boxed().toList();
        assertThat(DeleteIds.normalize(hundred)).hasSize(100);
        List<Long> hundredOne = LongStream.rangeClosed(1, 101).boxed().toList();
        assertThatThrownBy(() -> DeleteIds.normalize(hundredOne)).hasMessage("한 번에 최대 100개까지 삭제할 수 있습니다.");
    }

    private List<Long> formationIds() {
        return em.getEntityManager().createQuery("SELECT f.formationId FROM Formation f", Long.class).getResultList();
    }

    private long count(String jpql) {
        return em.getEntityManager().createQuery(jpql, Long.class).getSingleResult();
    }
}
