package com.lineupmaker.formation.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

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

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public FormationQuarterReferee(Formation formation, Integer quarter, String refereeName) {
        this.formation = formation;
        this.quarter = quarter;
        this.refereeName = refereeName;
    }
}
