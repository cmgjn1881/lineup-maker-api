package com.lineupmaker.formation.service;

import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.dto.FormationPlayerResponse;
import com.lineupmaker.formation.dto.FormationResponse;
import com.lineupmaker.formation.dto.PlayerPlacementDto;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 포메이션 생성·수정 시 배치와 심판이 한꺼번에(JDBC 배치 INSERT) 저장되는지 확인한다.
 * 4쿼터 × 11명처럼 배치가 많아도 모두 저장되고, 수정하면 이전 배치·심판은 새 값으로 바뀐다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({FormationService.class, TeamAccess.class})
class FormationSaveTest {

    @Autowired private TestEntityManager em;
    @Autowired private FormationService formationService;

    private UUID owner;
    private Long teamId;
    private final List<Long> playerIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Users user = em.persist(Users.builder().username("주인").build());
        owner = user.getUserId();
        Team team = em.persist(Team.builder().owner(user).name("FC 주인").build());
        teamId = team.getTeamId();
        for (int number = 1; number <= 11; number++) {
            playerIds.add(em.persist(Player.builder().team(team).name("선수" + number).position("MF")
                    .backNumber(number).build()).getPlayerId());
        }
        em.flush();
        em.clear();
    }

    @Test
    void createSavesAllPlacementsAndReferees() {
        FormationCreateRequest request = request(4, 100);
        request.setReferees(Map.of(1, "김심판", 2, " ", 3, "이심판"));

        Long formationId = formationService.createFormation(request, owner).getFormationId();
        em.flush();
        em.clear();

        FormationResponse saved = formationService.getFormationDetails(formationId, owner);
        assertThat(saved.getPlacements()).hasSize(44);
        assertThat(saved.getPlacements()).extracting(FormationPlayerResponse::getCoordX).containsOnly(100);
        assertThat(saved.getPlacements()).extracting(FormationPlayerResponse::getQuarter).containsOnly(1, 2, 3, 4);
        // 이름이 비어 있는 쿼터(2쿼터)는 저장하지 않는다
        assertThat(saved.getReferees()).containsOnly(Map.entry(1, "김심판"), Map.entry(3, "이심판"));
    }

    @Test
    void updateReplacesPlacementsAndReferees() {
        FormationCreateRequest create = request(4, 100);
        create.setReferees(Map.of(1, "김심판"));
        Long formationId = formationService.createFormation(create, owner).getFormationId();
        em.flush();
        em.clear();

        FormationCreateRequest update = request(2, 500);
        update.setReferees(Map.of(2, "박심판"));
        formationService.updateFormation(formationId, update, owner);
        em.flush();
        em.clear();

        FormationResponse saved = formationService.getFormationDetails(formationId, owner);
        assertThat(saved.getPlacements()).hasSize(22);
        assertThat(saved.getPlacements()).extracting(FormationPlayerResponse::getCoordX).containsOnly(500);
        assertThat(saved.getReferees()).containsOnly(Map.entry(2, "박심판"));
    }

    /** 11명 전원을 1쿼터부터 quarters쿼터까지 배치하는 요청 */
    private FormationCreateRequest request(int quarters, int coordX) {
        List<PlayerPlacementDto> placements = new ArrayList<>();
        for (int quarter = 1; quarter <= quarters; quarter++) {
            for (Long playerId : playerIds) {
                PlayerPlacementDto dto = new PlayerPlacementDto();
                dto.setPlayerId(playerId);
                dto.setQuarter(quarter);
                dto.setCoordX(coordX);
                dto.setCoordY(200);
                placements.add(dto);
            }
        }
        FormationCreateRequest request = new FormationCreateRequest();
        request.setTeamId(teamId);
        request.setName("라인업");
        request.setPlacements(placements);
        return request;
    }
}
