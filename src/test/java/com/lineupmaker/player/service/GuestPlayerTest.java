package com.lineupmaker.player.service;

import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.player.dto.PlayerCreateRequest;
import com.lineupmaker.player.dto.PlayerResponse;
import com.lineupmaker.player.dto.PlayerUpdateRequest;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 용병: 등번호 없이 추가하고, 정규 선수(30명)와 따로 팀당 10명까지.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({PlayerService.class, TeamAccess.class})
class GuestPlayerTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private PlayerService playerService;

    private UUID ownerId;
    private Long teamId;

    @BeforeEach
    void setUp() {
        Users owner = em.persist(Users.builder().username("owner").build());
        Team team = em.persist(Team.builder().owner(owner).name("FC 테스트").build());
        ownerId = owner.getUserId();
        teamId = team.getTeamId();
    }

    @Test
    void createsGuestWithoutBackNumber() {
        Player guest = playerService.createPlayer(teamId, guestRequest("용병1"), ownerId);

        assertThat(guest.isGuest()).isTrue();
        assertThat(guest.getBackNumber()).isNull();
        PlayerResponse response = new PlayerResponse(guest);
        assertThat(response.isGuest()).isTrue();
        assertThat(response.getNumber()).isNull();
    }

    @Test
    void rejectsGuestWithBackNumber() {
        PlayerCreateRequest request = guestRequest("용병");
        request.setBackNumber(7);

        assertThatThrownBy(() -> playerService.createPlayer(teamId, request, ownerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("용병은 등번호를 입력할 수 없습니다.");
    }

    @Test
    void regularPlayerStillRequiresBackNumber() {
        PlayerCreateRequest request = new PlayerCreateRequest();
        request.setName("정규");
        request.setPosition("FW");

        assertThatThrownBy(() -> playerService.createPlayer(teamId, request, ownerId))
                .hasMessage("등번호를 입력해 주세요.");
    }

    @Test
    void limitsGuestsToTenSeparatelyFromRegularPlayers() {
        for (int i = 1; i <= PlayerService.MAX_GUESTS_PER_TEAM; i++) {
            playerService.createPlayer(teamId, guestRequest("용병" + i), ownerId);
        }

        assertThatThrownBy(() -> playerService.createPlayer(teamId, guestRequest("용병11"), ownerId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("용병은 팀당 최대 10명까지 추가할 수 있습니다.");

        // 용병이 가득 차도 정규 선수는 30명까지 추가된다
        for (int n = 1; n <= 30; n++) {
            playerService.createPlayer(teamId, regularRequest("정규" + n, n), ownerId);
        }
        assertThatThrownBy(() -> playerService.createPlayer(teamId, regularRequest("정규31", 31), ownerId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("선수는 팀당 최대 30명까지 생성할 수 있습니다.");
    }

    @Test
    void updatesGuestNameAndPositionButNotBackNumber() {
        Player guest = playerService.createPlayer(teamId, guestRequest("용병"), ownerId);

        PlayerUpdateRequest rename = new PlayerUpdateRequest();
        rename.setName("새이름");
        rename.setPosition("DF");
        Player updated = playerService.updatePlayer(guest.getPlayerId(), rename, ownerId);
        assertThat(updated.getName()).isEqualTo("새이름");
        assertThat(updated.getPosition()).isEqualTo("DF");
        assertThat(updated.isGuest()).isTrue();

        PlayerUpdateRequest withNumber = new PlayerUpdateRequest();
        withNumber.setBackNumber(10);
        assertThatThrownBy(() -> playerService.updatePlayer(guest.getPlayerId(), withNumber, ownerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("용병은 등번호를 입력할 수 없습니다.");
        assertThat(updated.getBackNumber()).isNull();
    }

    private PlayerCreateRequest guestRequest(String name) {
        PlayerCreateRequest request = new PlayerCreateRequest();
        request.setName(name);
        request.setPosition("MF");
        request.setGuest(true);
        return request;
    }

    private PlayerCreateRequest regularRequest(String name, int backNumber) {
        PlayerCreateRequest request = new PlayerCreateRequest();
        request.setName(name);
        request.setPosition("FW");
        request.setBackNumber(backNumber);
        return request;
    }
}
