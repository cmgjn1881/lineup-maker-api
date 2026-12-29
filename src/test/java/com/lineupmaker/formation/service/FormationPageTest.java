package com.lineupmaker.formation.service;

import com.lineupmaker.team.service.TeamAccess;
import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 포메이션 목록 페이징(무한 스크롤)과 정렬: 수정 시각(updatedAt, 기본)·경기 날짜(matchAt).
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({FormationService.class, TeamAccess.class})
class FormationPageTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private FormationService formationService;

    private UUID userId;
    private Long teamId;
    private final List<Long> createdIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Users user = em.persist(Users.builder().username("me").build());
        Team team = em.persist(Team.builder().owner(user).name("FC 테스트").build());
        Users other = em.persist(Users.builder().username("other").build());
        Team othersTeam = em.persist(Team.builder().owner(other).name("남의 팀").build());
        userId = user.getUserId();
        teamId = team.getTeamId();

        for (int i = 1; i <= 25; i++) {
            Formation f = em.persist(Formation.builder().user(user).team(team).name(String.format("F%02d", i)).build());
            createdIds.add(f.getFormationId());
        }
        em.persist(Formation.builder().user(other).team(othersTeam).name("남의 포메이션").build());
        em.flush();
        em.clear();
    }

    @Test
    void newFormationStartsWithUpdatedAtEqualToCreatedAt() {
        Formation f = em.find(Formation.class, createdIds.get(0));
        assertThat(f.getUpdatedAt()).isEqualTo(f.getCreatedAt().toInstant(java.time.ZoneOffset.UTC));
    }

    @Test
    void pagesThroughAllFormationsWithoutDuplicatesInUpdatedAtOrder() {
        List<Formation> all = new ArrayList<>();
        Page<Formation> slice;
        int page = 0;
        do {
            slice = formationService.getFormationPage(userId, teamId, null, page++, 10);
            all.addAll(slice.getContent());
        } while (slice.hasNext());

        assertThat(page).isEqualTo(3); // 10 + 10 + 5
        assertThat(all).extracting(Formation::getFormationId).doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(createdIds); // 남의 팀 포메이션은 없다
        assertThat(all).isSortedAccordingTo(
                Comparator.comparing(Formation::getUpdatedAt).thenComparing(Formation::getFormationId).reversed());
    }

    @Test
    void lastPageHasNoNext() {
        Page<Formation> last = formationService.getFormationPage(userId, teamId, null, 2, 10);
        assertThat(last.getContent()).hasSize(5);
        assertThat(last.hasNext()).isFalse();

        Page<Formation> beyond = formationService.getFormationPage(userId, teamId, null, 3, 10);
        assertThat(beyond.getContent()).isEmpty();
        assertThat(beyond.hasNext()).isFalse();
    }

    @Test
    void editedFormationMovesToTopOfFirstPage() throws InterruptedException {
        Long oldest = createdIds.get(0);
        Thread.sleep(5);

        FormationCreateRequest request = new FormationCreateRequest();
        request.setName("수정됨");
        formationService.updateFormation(oldest, request, userId);
        em.flush();
        em.clear();

        Page<Formation> first = formationService.getFormationPage(userId, teamId, "updatedAt", 0, 10);
        assertThat(first.getContent().get(0).getFormationId()).isEqualTo(oldest);
        assertThat(first.getContent().get(0).getName()).isEqualTo("수정됨");
    }

    @Test
    void totalCountIsSameOnEveryPage() {
        for (int page = 0; page <= 3; page++) { // 3페이지는 빈 페이지
            assertThat(formationService.getFormationPage(userId, teamId, null, page, 10).getTotalElements())
                    .as("page %d", page).isEqualTo(25); // 남의 팀 포메이션은 세지 않는다
        }
    }

    @Test
    void sortsByMatchAtUpcomingFirstThenPastThenWithoutMatch() {
        Instant now = Instant.parse("2026-12-29T12:00:00Z");
        setMatchAt(createdIds.get(0), Instant.parse("2026-11-10T10:00:00Z")); // F01: 지난 경기
        setMatchAt(createdIds.get(1), Instant.parse("2027-02-05T10:00:00Z")); // F02: 다가오는 경기
        setMatchAt(createdIds.get(2), Instant.parse("2026-12-01T10:00:00Z")); // F03: 지난 경기 (최근)
        setMatchAt(createdIds.get(3), Instant.parse("2027-01-08T10:00:00Z")); // F04: 다가오는 경기 (가장 가까움)
        setMatchAt(createdIds.get(4), Instant.parse("2027-01-22T10:00:00Z")); // F05: 다가오는 경기
        em.flush();
        em.clear();

        List<Formation> all = formationService.getFormationPage(userId, teamId, "matchAt", 0, 50, now).getContent();

        assertThat(all).extracting(Formation::getName).startsWith("F04", "F05", "F02", "F03", "F01");
        // 경기 날짜가 없는 포메이션은 맨 뒤에 formationId 역순으로 온다
        assertThat(all.subList(5, all.size())).allMatch(f -> f.getMatchAt() == null)
                .isSortedAccordingTo(Comparator.comparing(Formation::getFormationId).reversed());

        // 페이지를 나눠 받아도 같은 순서다
        List<Long> paged = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            formationService.getFormationPage(userId, teamId, "matchAt", page, 10, now).getContent()
                    .forEach(f -> paged.add(f.getFormationId()));
        }
        assertThat(paged).containsExactlyElementsOf(all.stream().map(Formation::getFormationId).toList());
    }

    @Test
    void oldOrUnknownSortValuesFallBackToUpdatedAtOrder() {
        List<Long> expected = formationService.getFormationPage(userId, teamId, null, 0, 50).getContent().stream()
                .map(Formation::getFormationId).toList();

        for (String sort : new String[]{"updatedAt", "createdAt", "name", "random"}) {
            assertThat(formationService.getFormationPage(userId, teamId, sort, 0, 50).getContent())
                    .as("sort=%s", sort).extracting(Formation::getFormationId).containsExactlyElementsOf(expected);
        }
    }

    private void setMatchAt(Long formationId, Instant matchAt) {
        em.find(Formation.class, formationId).updateMatchInfo(matchAt, null, null, false);
    }

    @Test
    void rejectsInvalidPageAndSize() {
        assertThatThrownBy(() -> formationService.getFormationPage(userId, teamId, null, -1, 10))
                .hasMessage("page는 0 이상이어야 합니다.");
        assertThatThrownBy(() -> formationService.getFormationPage(userId, teamId, null, 0, 0))
                .hasMessage("size는 1~50 사이여야 합니다.");
        assertThatThrownBy(() -> formationService.getFormationPage(userId, teamId, null, 0, 51))
                .hasMessage("size는 1~50 사이여야 합니다.");
    }
}
