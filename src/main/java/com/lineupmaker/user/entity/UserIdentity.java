package com.lineupmaker.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 로그인 수단. 계정(Users) 하나에 카카오·구글을 하나씩 연결할 수 있다.
 * 팀·라인업은 계정에 붙고, 로그인 수단은 그 계정에 들어가는 방법이다.
 * (provider, provider_id)는 전체에서 유일하고, 계정마다 provider는 하나씩만 가진다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "user_identity")
public class UserIdentity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "identity_id")
    private Long identityId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "provider_id", nullable = false)
    private String providerId;

    private String email;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;

    public UserIdentity(Users user, String provider, String providerId, String email) {
        this(user, provider, providerId, email, Instant.now());
    }

    public UserIdentity(Users user, String provider, String providerId, String email, Instant linkedAt) {
        this.user = user;
        this.provider = provider;
        this.providerId = providerId;
        this.email = email;
        this.linkedAt = linkedAt;
    }

    public void updateEmail(String email) {
        this.email = email;
    }
}
