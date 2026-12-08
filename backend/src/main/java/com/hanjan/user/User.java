package com.hanjan.user;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 회원 → users 테이블 ("user"는 H2·MySQL 예약어라 users로 씀)
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String loginId;

    @Column(nullable = false, length = 100)
    private String passwordHash;   // BCrypt 해시 (평문 저장 금지)

    @Column(nullable = false, unique = true, length = 12)
    private String nickname;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** 관리자 코드로 가입한 회원이면 true. 기존 회원은 false로 채워짐 */
    @Column(name = "is_admin", nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean admin;

    protected User() {}   // JPA용

    public User(String loginId, String passwordHash, String nickname) {
        this(loginId, passwordHash, nickname, false);
    }

    public User(String loginId, String passwordHash, String nickname, boolean admin) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.admin = admin;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public String getNickname() { return nickname; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isAdmin() { return admin; }
}
