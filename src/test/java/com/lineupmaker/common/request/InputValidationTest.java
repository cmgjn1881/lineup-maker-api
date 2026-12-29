package com.lineupmaker.common.request;

import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.dto.PlayerPlacementDto;
import com.lineupmaker.formation.service.FormationService;
import com.lineupmaker.player.dto.PlayerCreateRequest;
import com.lineupmaker.player.dto.PlayerUpdateRequest;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.service.PlayerService;
import com.lineupmaker.team.dto.TeamUpdateRequest;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.service.TeamService;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 이름 누락·길이 초과·같은 쿼터 중복 배치를 DB 오류(500) 전에 400(IllegalArgumentException)으로 막는다.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({PlayerService.class, FormationService.class, TeamService.class, TeamAccess.class})
class InputValidationTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private PlayerService playerService;
    @Autowired
    private FormationService formationService;
    @Autowired
    private TeamService teamService;

    private UUID ownerId;
    private Long teamId;
    private Player player;

    @BeforeEach
    void setUp() {
        Users owner = em.persist(Users.builder().username("owner").build());
        Team team = em.persist(Team.builder().owner(owner).name("FC 테스트").build());
        player = em.persist(Player.builder().team(team).name("가").position("GK").backNumber(1).build());
        em.flush();
        ownerId = owner.getUserId();
        teamId = team.getTeamId();
    }

    @Test
    void textInputMessagesUseCorrectParticlesAndCountCharacters() {
        assertThatThrownBy(() -> TextInput.require(null, "선수 이름", 50)).hasMessage("선수 이름을 입력해 주세요.");
        assertThatThrownBy(() -> TextInput.require("  ", "경기 장소", 100)).hasMessage("경기 장소를 입력해 주세요.");
        assertThatThrownBy(() -> TextInput.require("가".repeat(51), "선수 이름", 50)).hasMessage("선수 이름은 50자 이하여야 합니다.");
        assertThatThrownBy(() -> TextInput.checkLength("a".repeat(101), "상대 팀", 100)).hasMessage("상대 팀은 100자 이하여야 합니다.");
        // 한글 50자는 통과 (바이트가 아니라 글자 수)
        assertThatCode(() -> TextInput.require("가".repeat(50), "선수 이름", 50)).doesNotThrowAnyException();
        assertThatCode(() -> TextInput.checkLength(null, "경기 장소", 100)).doesNotThrowAnyException();
    }

    @Test
    void playerNameAndPositionAreValidated() {
        PlayerCreateRequest noName = new PlayerCreateRequest();
        noName.setPosition("FW");
        noName.setBackNumber(9);
        assertThatThrownBy(() -> playerService.createPlayer(teamId, noName, ownerId)).hasMessage("선수 이름을 입력해 주세요.");

        PlayerCreateRequest longPosition = new PlayerCreateRequest();
        longPosition.setName("나");
        longPosition.setPosition("A".repeat(21));
        longPosition.setBackNumber(9);
        assertThatThrownBy(() -> playerService.createPlayer(teamId, longPosition, ownerId)).hasMessage("포지션은 20자 이하여야 합니다.");

        PlayerUpdateRequest blankName = new PlayerUpdateRequest();
        blankName.setName(" ");
        assertThatThrownBy(() -> playerService.updatePlayer(player.getPlayerId(), blankName, ownerId))
                .hasMessage("선수 이름을 입력해 주세요.");
    }

    @Test
    void formationNameIsRequiredOnCreateOnly() {
        FormationCreateRequest noName = new FormationCreateRequest();
        noName.setTeamId(teamId);
        assertThatThrownBy(() -> formationService.createFormation(noName, ownerId)).hasMessage("포메이션 이름을 입력해 주세요.");

        FormationCreateRequest create = new FormationCreateRequest();
        create.setTeamId(teamId);
        create.setName("A");
        Long formationId = formationService.createFormation(create, ownerId).getFormationId();

        // 수정에서 이름을 보내지 않으면 기존 이름 유지
        FormationCreateRequest keepName = new FormationCreateRequest();
        assertThat(formationService.updateFormation(formationId, keepName, ownerId).getName()).isEqualTo("A");

        FormationCreateRequest longPlace = new FormationCreateRequest();
        longPlace.setMatchPlace("가".repeat(101));
        assertThatThrownBy(() -> formationService.updateFormation(formationId, longPlace, ownerId))
                .hasMessage("경기 장소는 100자 이하여야 합니다.");
    }

    @Test
    void samePlayerTwiceInSameQuarterIsRejected() {
        FormationCreateRequest request = new FormationCreateRequest();
        request.setTeamId(teamId);
        request.setName("중복");
        request.setPlacements(List.of(placement(1, 10), placement(1, 20)));

        assertThatThrownBy(() -> formationService.createFormation(request, ownerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("같은 쿼터에 같은 선수를 두 번 배치할 수 없습니다: 1쿼터, 선수 ID " + player.getPlayerId());

        // 다른 쿼터라면 괜찮다
        request.setPlacements(List.of(placement(1, 10), placement(2, 20)));
        assertThatCode(() -> formationService.createFormation(request, ownerId)).doesNotThrowAnyException();
    }

    @Test
    void placementWithoutQuarterOrCoordinatesIsRejected() {
        FormationCreateRequest request = new FormationCreateRequest();
        request.setTeamId(teamId);
        request.setName("좌표 없음");
        PlayerPlacementDto noCoord = placement(1, 10);
        noCoord.setCoordX(null);
        request.setPlacements(List.of(noCoord));

        assertThatThrownBy(() -> formationService.createFormation(request, ownerId))
                .hasMessage("배치에는 쿼터와 좌표(coordX, coordY)가 모두 있어야 합니다.");
    }

    @Test
    void teamNameIsRequiredWhenRenaming() {
        TeamUpdateRequest noName = new TeamUpdateRequest();
        assertThatThrownBy(() -> teamService.updateTeam(teamId, noName, ownerId)).hasMessage("팀 이름을 입력해 주세요.");
    }

    private PlayerPlacementDto placement(int quarter, int coord) {
        PlayerPlacementDto dto = new PlayerPlacementDto();
        dto.setPlayerId(player.getPlayerId());
        dto.setQuarter(quarter);
        dto.setCoordX(coord);
        dto.setCoordY(coord);
        return dto;
    }
}
