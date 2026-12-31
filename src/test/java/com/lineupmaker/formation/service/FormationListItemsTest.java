package com.lineupmaker.formation.service;

import com.lineupmaker.formation.dto.FormationThumbnailPoint;
import com.lineupmaker.formation.repository.FormationListRow;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class FormationListItemsTest {

    private record Row(Long getFormationId, Integer getQuarter, Integer getCoordX, Integer getCoordY,
                       Integer getBackNumber, String getPosition, boolean getGuest) implements FormationListRow {
    }

    private static Row row(int quarter, int coordX, int backNumber, String position, boolean guest) {
        return new Row(1L, quarter, coordX, 100, backNumber, position, guest);
    }

    @Test
    void thumbnailUsesFirstQuarterOnly() {
        List<FormationListRow> rows = List.of(
                row(1, 500, 1, "GK", false),
                row(1, 300, 0, "MF", true),
                row(2, 700, 9, "FW", false));

        assertThat(FormationListItems.thumbnail(rows))
                .extracting(FormationThumbnailPoint::getCoordX, FormationThumbnailPoint::getPosition,
                        FormationThumbnailPoint::isGuest)
                .containsExactly(tuple(500, "GK", false), tuple(300, "MF", true));
    }

    @Test
    void filledQuartersCountsDistinctQuarters() {
        // 1쿼터 2명, 2쿼터·4쿼터 1명씩 → 3개 쿼터
        List<FormationListRow> rows = List.of(
                row(1, 1, 1, "GK", false),
                row(1, 2, 9, "FW", false),
                row(2, 1, 1, "GK", false),
                row(4, 2, 9, "FW", false));

        assertThat(FormationListItems.filledQuarters(rows)).isEqualTo(3);
        assertThat(FormationListItems.filledQuarters(List.of())).isZero();
        assertThat(FormationListItems.thumbnail(List.of())).isEmpty();
    }
}
