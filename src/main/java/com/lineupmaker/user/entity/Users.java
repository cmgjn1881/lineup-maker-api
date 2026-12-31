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

    // DB의 유일 인덱스(unique_local_email_idx)는 provider = 'local'인 행에만 걸린다.
    // 카카오·구글 계정은 같은 이메일이어도 별개 계정이라 겹칠 수 있다.
    private String email;

    // --- 아래 password, status, is_verified, provider, provider_id는 예전 구조의 컬럼이다.
    // 로그인 수단은 user_identity, 탈퇴는 행 삭제로 바뀌어 코드에서 읽지 않는다 (운영 DB에서 status가 ACTIVE가
    // 아닌 사용자, user_identity가 없는 사용자 모두 0명 확인, 2026-12-31). 컬럼을 지울 때 함께 지운다.

    @Column(nullable = true, length = 60)
    private String password;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "is_verified", nullable = false)
    private Boolean isVerified = false;

    // 새 계정에도 계속 채운다. 비워서 'local'이 되면 위 이메일 유일 인덱스에 걸린다.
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
}
