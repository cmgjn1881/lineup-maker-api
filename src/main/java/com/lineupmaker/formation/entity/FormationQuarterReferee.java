package com.lineupmaker.formation.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "formation_quarter_referee")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FormationQuarterReferee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "formation_id", nullable = false)
    private Formation formation;

    @Column(nullable = false)
    private Integer quarter;

    @Column(name = "referee_name")
    private String refereeName;

    // 저장은 JDBC(FormationQuarterRefereeBatchRepository)로 하고 created_at도 거기서 UTC로 넣는다.
    // 엔티티로 저장할 때도 같은 기준이 되도록 생성자에서 UTC로 채운다.
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public FormationQuarterReferee(Formation formation, Integer quarter, String refereeName) {
        this.formation = formation;
        this.quarter = quarter;
        this.refereeName = refereeName;
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
