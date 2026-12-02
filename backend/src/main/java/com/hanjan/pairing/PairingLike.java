package com.hanjan.pairing;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 조합 좋아요 → pairing_like 테이블.
 * pairKey: "술|안주" (예: 소주|삼겹살구이), clientId: 브라우저마다 만든 ID
 * UNIQUE(pair_key, client_id)로 한 브라우저가 같은 조합에 한 번만 누르게 함
 * (좋아요를 회원 전용으로 바꾸면 client_id 대신 user_id를 쓰면 됨)
 */
@Entity
@Table(name = "pairing_like", uniqueConstraints = @UniqueConstraint(columnNames = {"pair_key", "client_id"}))
public class PairingLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pair_key", nullable = false, length = 120)
    private String pairKey;

    @Column(name = "client_id", nullable = false, length = 64)
    private String clientId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PairingLike() {}

    public PairingLike(String pairKey, String clientId) {
        this.pairKey = pairKey;
        this.clientId = clientId;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getPairKey() { return pairKey; }
    public String getClientId() { return clientId; }
}
