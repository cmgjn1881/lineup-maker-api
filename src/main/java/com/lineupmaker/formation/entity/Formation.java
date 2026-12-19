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

    // 경기 일정 (선택). 모두 비어 있을 수 있다. match_at은 created_at과 같이 UTC로 저장한다.
    @Column(name = "match_at")
    private LocalDateTime matchAt;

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
        this.createdAt = LocalDateTime.now();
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
            return;
        }
        if (matchAt != null) {
            this.matchAt = LocalDateTime.ofInstant(matchAt, ZoneOffset.UTC);
        }
        if (matchPlace != null) {
            this.matchPlace = matchPlace.isBlank() ? null : matchPlace.trim();
        }
        if (opponent != null) {
            this.opponent = opponent.isBlank() ? null : opponent.trim();
        }
    }

    public Instant getMatchAtInstant() {
        return matchAt == null ? null : matchAt.toInstant(ZoneOffset.UTC);
    }

    public void updateName(String name) {
        if (name != null) {
            this.name = name;
        }
    }
}
