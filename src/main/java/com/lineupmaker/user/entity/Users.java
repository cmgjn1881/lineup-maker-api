package com.lineupmaker.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users")
public class Users {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "user_id")
    private UUID userId;

    @Column(unique = true, nullable = true)
    private String email;

    @Column(nullable = true, length = 60)
    private String password;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "is_verified", nullable = false)
    private Boolean isVerified = false;

    @Column(nullable = false, length = 20)
    private String provider = "local";

    @Column(name = "provider_id", nullable = true)
    private String providerId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Builder
    public Users(UUID userId, String email, String password, String username, String status, String provider, String providerId, Boolean isVerified) {
        this.userId = userId;
        this.email = email;
        this.password = password;
        this.username = username;
        this.status = status != null ? status : "ACTIVE";
        this.provider = provider != null ? provider : "local";
        this.providerId = providerId;
        this.isVerified = isVerified != null ? isVerified : false;
        // created_at은 시간대 없는 컬럼이라 서버 시간대와 상관없이 UTC 기준으로 저장한다 (Formation과 같은 기준)
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    public void updateUsername(String newUsername) {
        this.username = newUsername;
    }

    public void updateEmail(String newEmail) {
        this.email = newEmail;
    }

    /** 탈퇴(WITHDRAWN) 상태였던 계정을 다시 쓸 때 */
    public void activate() {
        this.status = "ACTIVE";
    }
}
