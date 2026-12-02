package com.hanjan.pairing;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 관리자가 수정하는 AI 프롬프트 → ai_prompt 테이블 (한 줄만 사용, id = "pairing")
 * 행이 없으면 PromptService의 기본 프롬프트를 씀
 */
@Entity
@Table(name = "ai_prompt")
public class AiPrompt {

    public static final String PAIRING = "pairing";

    @Id
    @Column(length = 30)
    private String id;

    @Column(nullable = false, length = 2000)
    private String systemPrompt;

    @Column(nullable = false, length = 4000)
    private String userTemplate;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(length = 20)
    private String updatedBy;

    protected AiPrompt() {}

    public AiPrompt(String id, String systemPrompt, String userTemplate, String updatedBy) {
        this.id = id;
        update(systemPrompt, userTemplate, updatedBy);
    }

    public void update(String systemPrompt, String userTemplate, String updatedBy) {
        this.systemPrompt = systemPrompt;
        this.userTemplate = userTemplate;
        this.updatedBy = updatedBy;
        this.updatedAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getSystemPrompt() { return systemPrompt; }
    public String getUserTemplate() { return userTemplate; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
}
