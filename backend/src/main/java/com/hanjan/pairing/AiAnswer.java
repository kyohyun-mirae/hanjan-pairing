package com.hanjan.pairing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** AI 답변 한 줄 → ai_answer 테이블 (질문 1 : 답변 N) */
@Entity
@Table(name = "ai_answer")
public class AiAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private AiQuestion question;

    /** 추천된 것 (예: 삼겹살구이) */
    @Column(nullable = false, length = 50)
    private String item;

    @Column(length = 500)
    private String reason;

    /** AI가 답한 순서 */
    @Column(name = "seq", nullable = false)
    private int position;

    protected AiAnswer() {}

    AiAnswer(AiQuestion question, String item, String reason, int position) {
        this.question = question;
        this.item = item.length() > 50 ? item.substring(0, 50) : item;
        this.reason = reason == null || reason.length() <= 500 ? reason : reason.substring(0, 500);
        this.position = position;
    }

    public Long getId() { return id; }
    public String getItem() { return item; }
    public String getReason() { return reason; }
    public int getPosition() { return position; }
}
