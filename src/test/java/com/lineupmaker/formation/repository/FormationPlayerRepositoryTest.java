package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.entity.FormationPlayer;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class FormationPlayerRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private FormationPlayerRepository repository;

    @Test
    void findFirstQuarterPointsByFormationIds_returnsOnlyFirstQuarterOfRequestedFormations() {
        Users user = em.persist(Users.builder().username("tester").build());
        Team team = em.persist(Team.builder().owner(user).name("FC 테스트").build());
        Player p1 = em.persist(Player.builder().team(team).name("가").position("GK").backNumber(1).build());
        Player p2 = em.persist(Player.builder().team(team).name("나").position("FW").backNumber(9).build());

        Formation a = em.persist(Formation.builder().user(user).team(team).name("A").build());
        Formation b = em.persist(Formation.builder().user(user).team(team).name("B").build());
        Formation other = em.persist(Formation.builder().user(user).team(team).name("C").build());

        em.persist(FormationPlayer.builder().formation(a).player(p1).quarter(1).coordX(500).coordY(900).build());
        em.persist(FormationPlayer.builder().formation(a).player(p2).quarter(1).coordX(500).coordY(150).build());
        em.persist(FormationPlayer.builder().formation(a).player(p2).quarter(2).coordX(300).coordY(150).build());
        em.persist(FormationPlayer.builder().formation(b).player(p1).quarter(1).coordX(510).coordY(880).build());
        em.persist(FormationPlayer.builder().formation(other).player(p1).quarter(1).coordX(1).coordY(1).build());
        em.flush();
        em.clear();

        List<FormationThumbnailRow> rows = repository.findFirstQuarterPointsByFormationIds(
                List.of(a.getFormationId(), b.getFormationId()));

        assertThat(rows).hasSize(3);
        assertThat(rows).extracting(FormationThumbnailRow::getFormationId)
                .containsOnly(a.getFormationId(), b.getFormationId());
        assertThat(rows).filteredOn(r -> r.getFormationId().equals(a.getFormationId()))
                .extracting(FormationThumbnailRow::getCoordY)
                .containsExactlyInAnyOrder(900, 150);
    }

    @Autowired
    private FormationRepository formationRepository;

    @Test
    void persistsMatchSchedule() {
        Users user = em.persist(Users.builder().username("tester").build());
        Team team = em.persist(Team.builder().owner(user).name("FC 테스트").build());
        Formation formation = Formation.builder().user(user).team(team).name("A").build();
        formation.updateMatchInfo(java.time.Instant.parse("2026-12-19T23:00:00Z"), "탄천 풋살장", "강남 유나이티드", false);
        Long id = em.persistAndFlush(formation).getFormationId();
        em.clear();

        Formation loaded = formationRepository.findById(id).orElseThrow();

        assertThat(loaded.getMatchAtInstant()).isEqualTo(java.time.Instant.parse("2026-12-19T23:00:00Z"));
        assertThat(loaded.getMatchPlace()).isEqualTo("탄천 풋살장");
        assertThat(loaded.getOpponent()).isEqualTo("강남 유나이티드");
    }
}
