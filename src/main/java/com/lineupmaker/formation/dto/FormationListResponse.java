package com.lineupmaker.formation.dto;

import com.lineupmaker.formation.entity.Formation;
import lombok.Getter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

@Getter
public class FormationListResponse {
    private final Long formationId;
    private final String name;
    private final Instant createdAt;
    /** 1쿼터 선수 위치. 목록 화면의 미니 피치 썸네일에 사용합니다. 배치가 없으면 빈 목록입니다. */
    private final List<FormationThumbnailPoint> thumbnail;
    /** 경기 일정 (선택). 홈의 "다가오는 경기"에 사용합니다. */
    private final Instant matchAt;
    private final String matchPlace;
    private final String opponent;

    /**
     * Formation 엔티티를 받아 DTO를 생성하는 생성자입니다. (썸네일 없음)
     */
    public FormationListResponse(Formation formation) {
        this(formation, List.of());
    }

    public FormationListResponse(Formation formation, List<FormationThumbnailPoint> thumbnail) {
        this.formationId = formation.getFormationId();
        this.name = formation.getName();
        this.createdAt = formation.getCreatedAt().toInstant(ZoneOffset.UTC);
        this.thumbnail = thumbnail;
        this.matchAt = formation.getMatchAtInstant();
        this.matchPlace = formation.getMatchPlace();
        this.opponent = formation.getOpponent();
    }
}
