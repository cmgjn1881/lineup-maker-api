package com.lineupmaker.formation.entity;

import com.lineupmaker.team.entity.Team;
import com.lineupmaker.user.entity.Users;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "formation")
public class Formation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "formation_id")
    private Long formationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user; // 포메이션 생성 사용자 (FK)

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team; // 대상 팀 (FK)

    @Column(nullable = false, length = 100)
    private String name; // 포메이션 이름 (예: 4-4-2)

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** 마지막 수정 시각. 생성 시 createdAt과 같은 시점이고, 포메이션을 수정할 때마다 touch()로 갱신한다. */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // 경기 일정 (선택). 모두 비어 있을 수 있다. match_at은 시점(Instant)이라 TIMESTAMPTZ 컬럼에 저장한다.
    @Column(name = "match_at")
    private Instant matchAt;

    @Column(name = "match_place", length = 100)
    private String matchPlace;

    @Column(name = "opponent", length = 100)
    private String opponent;

    @OneToMany(mappedBy = "formation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FormationQuarterReferee> quarterReferees = new ArrayList<>();

    @Builder
    public Formation(Users user, Team team, String name) {
        this.user = user;
        this.team = team;
        this.name = name;
        // created_at은 시간대 없는 컬럼이라 UTC 기준으로 저장한다 (응답에서 UTC로 읽는다).
        // 서버 시간대(로컬 Mac은 KST, Render는 UTC)와 상관없이 updatedAt과 같은 시점이 된다.
        Instant now = Instant.now();
        this.createdAt = LocalDateTime.ofInstant(now, ZoneOffset.UTC);
        this.updatedAt = now;
    }

    /**
     * 수정 시각을 현재로 갱신한다.
     * 배치만 바꾸는 수정은 formation 행 자체가 바뀌지 않아 JPA 자동 갱신(@PreUpdate)이 동작하지 않으므로,
     * 수정 API에서 직접 호출한다.
     */
    public void touch() {
        this.updatedAt = Instant.now();
    }

    /**
     * 경기 일정을 반영한다.
     * - clear가 true면 세 값을 모두 지운다.
     * - 그 외에는 null이 아닌 값만 바꾼다. 경기 정보를 모르는 구버전 앱이 수정 요청을 보내도
     *   기존 경기 정보가 지워지지 않게 하기 위해서다. 빈 문자열은 해당 값을 지운다.
     */
    public void updateMatchInfo(Instant matchAt, String matchPlace, String opponent, boolean clear) {
        if (clear) {
            this.matchAt = null;
            this.matchPlace = null;
            this.opponent = null;
        }
        if (matchAt != null) {
            this.matchAt = matchAt;
        }
        if (matchPlace != null) {
            this.matchPlace = matchPlace.isBlank() ? null : matchPlace.trim();
        }
        if (opponent != null) {
            this.opponent = opponent.isBlank() ? null : opponent.trim();
        }
    }

    public Instant getMatchAtInstant() {
        return matchAt;
    }

    public void updateName(String name) {
        if (name != null) {
            this.name = name;
        }
    }
}
