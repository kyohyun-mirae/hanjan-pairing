package com.hanjan.pairing;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * AI에게 한 질문 기록 → ai_question 테이블 (답변은 ai_answer)
 * pairing 테이블은 "지금 보여 줄 추천"이라 다시 추천하면 바뀌지만, 이 기록은 지우지 않고 계속 쌓음
 * → 예전에 AI가 추천했던 조합도 언제든 다시 볼 수 있음
 *  - refresh: "AI에게 다시 추천받기"로 물어본 것인지
 *  - model: 답한 AI 모델 이름
 */
@Entity
@Table(name = "ai_question", indexes = @Index(columnList = "kind, subject"))
public class AiQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PairingKind kind;

    @Column(nullable = false, length = 50)
    private String subject;

    @Column(nullable = false)
    private boolean refresh;

    @Column(length = 50)
    private String model;

    @Column(nullable = false)
    private LocalDateTime askedAt;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<AiAnswer> answers = new ArrayList<>();

    protected AiQuestion() {}

    public AiQuestion(PairingKind kind, String subject, boolean refresh, String model, List<PairingItem> items) {
        this.kind = kind;
        this.subject = subject;
        this.refresh = refresh;
        this.model = model;
        this.askedAt = LocalDateTime.now();
        for (PairingItem item : items) {
            answers.add(new AiAnswer(this, item.name(), item.reason(), answers.size()));
        }
    }

    public Long getId() { return id; }
    public PairingKind getKind() { return kind; }
    public String getSubject() { return subject; }
    public boolean isRefresh() { return refresh; }
    public String getModel() { return model; }
    public LocalDateTime getAskedAt() { return askedAt; }
    public List<AiAnswer> getAnswers() { return answers; }
}
