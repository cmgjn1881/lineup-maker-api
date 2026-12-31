package com.lineupmaker.formation.service;

import com.lineupmaker.formation.dto.FormationThumbnailPoint;
import com.lineupmaker.formation.repository.FormationListRow;

import java.util.List;

/** 포메이션 한 개의 배치 줄(FormationListRow)로 목록 항목의 썸네일과 작성 쿼터 수를 만든다. */
final class FormationListItems {

    private FormationListItems() {
    }

    /** 썸네일: 1쿼터 배치만 쓴다. */
    static List<FormationThumbnailPoint> thumbnail(List<FormationListRow> rows) {
        return rows.stream()
                .filter(row -> row.getQuarter() == 1)
                .map(row -> new FormationThumbnailPoint(
                        row.getCoordX(), row.getCoordY(), row.getBackNumber(), row.getPosition(), row.getGuest()))
                .toList();
    }

    /** "N/4쿼터 작성": 선수가 한 명 이상 배치된 쿼터 수. 배치가 없으면 0. */
    static int filledQuarters(List<FormationListRow> rows) {
        return (int) rows.stream().map(FormationListRow::getQuarter).distinct().count();
    }
}
