package com.lineupmaker.formation.entity;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class FormationMatchInfoTest {

    private Formation formation() {
        return Formation.builder().name("12/20 vs 강남").build();
    }

    @Test
    void setsValuesAndConvertsTimeToUtc() {
        Formation formation = formation();

        formation.updateMatchInfo(Instant.parse("2026-12-19T23:00:00Z"), " 탄천 풋살장 ", "강남 유나이티드", false);

        assertThat(formation.getMatchAtInstant()).isEqualTo(Instant.parse("2026-12-19T23:00:00Z"));
        assertThat(formation.getMatchPlace()).isEqualTo("탄천 풋살장");
        assertThat(formation.getOpponent()).isEqualTo("강남 유나이티드");
    }

    @Test
    void keepsExistingValuesWhenFieldsAreMissing() {
        // 구버전 앱의 수정 요청처럼 경기 정보를 보내지 않으면 기존 값을 유지한다
        Formation formation = formation();
        formation.updateMatchInfo(Instant.parse("2026-12-19T23:00:00Z"), "탄천 풋살장", "강남 유나이티드", false);

        formation.updateMatchInfo(null, null, null, false);

        assertThat(formation.getMatchAtInstant()).isNotNull();
        assertThat(formation.getMatchPlace()).isEqualTo("탄천 풋살장");
        assertThat(formation.getOpponent()).isEqualTo("강남 유나이티드");
    }

    @Test
    void blankStringClearsOnlyThatField() {
        Formation formation = formation();
        formation.updateMatchInfo(Instant.parse("2026-12-19T23:00:00Z"), "탄천 풋살장", "강남 유나이티드", false);

        formation.updateMatchInfo(null, " ", null, false);

        assertThat(formation.getMatchPlace()).isNull();
        assertThat(formation.getOpponent()).isEqualTo("강남 유나이티드");
    }

    @Test
    void clearRemovesEverything() {
        Formation formation = formation();
        formation.updateMatchInfo(Instant.parse("2026-12-19T23:00:00Z"), "탄천 풋살장", "강남 유나이티드", false);

        formation.updateMatchInfo(Instant.parse("2027-01-01T00:00:00Z"), "무시됨", "무시됨", true);

        assertThat(formation.getMatchAtInstant()).isNull();
        assertThat(formation.getMatchPlace()).isNull();
        assertThat(formation.getOpponent()).isNull();
    }
}
