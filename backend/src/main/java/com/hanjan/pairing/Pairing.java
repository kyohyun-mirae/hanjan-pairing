package com.hanjan.pairing;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 추천된 조합 한 건 → pairing 테이블 (기획서의 AI 결과 캐싱)
 * 한 번 AI가 추천한 조합을 저장해 두고, 같은 항목을 다시 고르면 AI를 부르지 않고 여기서 꺼냄
 *  - kind:    DRINK(술 → 안주) / FOOD(안주 → 술) / COCKTAIL(칵테일 → 안주)
 *  - subject: 고른 것 (예: 소주),  item: 추천된 것 (예: 삼겹살구이)
 *  - source:  SEED(기본 데이터) / AI
 */
@Entity
@Table(name = "pairing",
        uniqueConstraints = @UniqueConstraint(columnNames = {"kind", "subject", "item"}),
        indexes = @Index(columnList = "kind, subject"))
public class Pairing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PairingKind kind;

    @Column(nullable = false, length = 50)
    private String subject;

    @Column(nullable = false, length = 50)
    private String item;

    @Column(length = 200)
    private String reason;

    @Column(nullable = false, length = 10)
    private String source;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected Pairing() {}

    public Pairing(PairingKind kind, String subject, String item, String reason, String source) {
        this.kind = kind;
        this.subject = subject;
        this.item = item;
        this.reason = reason;
        this.source = source;
        this.createdAt = LocalDateTime.now();
    }

    /** 좋아요·랭킹에 쓰는 키. 항상 "술(또는 칵테일)|안주" 순서 */
    public String pairKey() {
        return kind == PairingKind.FOOD ? item + "|" + subject : subject + "|" + item;
    }

    public Long getId() { return id; }
    public PairingKind getKind() { return kind; }
    public String getSubject() { return subject; }
    public String getItem() { return item; }
    public String getReason() { return reason; }
    public String getSource() { return source; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
