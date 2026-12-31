package com.lineupmaker.player.entity;

import com.lineupmaker.team.entity.Team;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "player")
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "player_id")
    private Long playerId;

    // ManyToOne: N명의 선수가 1개의 팀에 속함
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team; // 팀 엔티티 참조 (team_id 외래키)

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 20) // 포지션 정보 (e.g., "FW", "MF")
    private String position;

    @Column(name = "back_number")
    private Integer backNumber; // 등번호 (용병은 null)

    /** 용병(게스트 선수) 여부. 용병은 등번호가 없고 정규 선수와 따로 인원을 센다. */
    @Column(name = "is_guest", nullable = false)
    private boolean guest;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Builder
    public Player(Team team, String name, String position, Integer backNumber, boolean guest) {
        this.team = team;
        this.name = name;
        this.position = position;
        this.backNumber = backNumber;
        this.guest = guest;
        // created_at은 시간대 없는 컬럼이라 서버 시간대와 상관없이 UTC 기준으로 저장한다 (Formation과 같은 기준)
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    /**
     * 선수 정보 수정 (Dirty Checking 활용)
     */
    public void updateDetails(String name, String position, Integer backNumber) {
        if (name != null) {
            this.name = name;
        }
        if (position != null) {
            this.position = position;
        }
        if (backNumber != null) {
            this.backNumber = backNumber;
        }
        // created_at은 변경하지 않음
    }
}
