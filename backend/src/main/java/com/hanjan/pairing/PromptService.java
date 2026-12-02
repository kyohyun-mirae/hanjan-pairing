package com.hanjan.pairing;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.hanjan.common.ApiException;

/**
 * AI 프롬프트 관리.
 *  - systemPrompt: AI의 역할과 말투 (예: "술·안주 페어링 전문가")
 *  - userTemplate: 매번 보내는 질문. 아래 자리표시자가 실제 값으로 바뀜
 *      {question}   예) 술 "소주"에 어울리는 안주
 *      {subject}    예) 소주
 *      {candidates} 고를 수 있는 후보 이름 목록 (쉼표로 연결)
 *  - 응답 형식(JSON) 안내는 코드가 항상 맨 뒤에 붙임 → 관리자가 프롬프트를 바꿔도 응답을 읽을 수 있음
 */
@Service
public class PromptService {

    public static final String DEFAULT_SYSTEM = """
            당신은 한국 술자리 문화를 잘 아는 술·안주 페어링 전문가예요.
            맛의 균형(기름짐, 산미, 탄산, 단맛, 매운맛, 감칠맛)을 근거로 추천하고,
            설명은 친근한 존댓말로 짧고 구체적으로 해요.""";

    public static final String DEFAULT_TEMPLATE = """
            {question} 3가지를 아래 후보 목록 안에서만 골라 주세요.
            후보: {candidates}

            - 이름은 후보에 적힌 그대로 쓰세요.
            - 이유는 맛의 궁합을 중심으로 한 문장(40자 이내)으로 써 주세요.
            - 셋 중 하나는 뻔하지 않지만 잘 어울리는 조합이면 좋아요.""";

    /** 관리자가 지울 수 없는 응답 형식 안내 */
    static final String RESPONSE_FORMAT = """


            [응답 형식]
            다른 설명 없이 아래 JSON만 출력하세요.
            {"items":[{"name":"후보에 있는 이름 그대로","reason":"이유 한 문장"}]}""";

    public record Prompt(String systemPrompt, String userTemplate, LocalDateTime updatedAt, String updatedBy,
                         boolean isDefault) {}

    private final AiPromptRepository repository;

    public PromptService(AiPromptRepository repository) {
        this.repository = repository;
    }

    public Prompt current() {
        return repository.findById(AiPrompt.PAIRING)
                .map(p -> new Prompt(p.getSystemPrompt(), p.getUserTemplate(), p.getUpdatedAt(), p.getUpdatedBy(), false))
                .orElse(new Prompt(DEFAULT_SYSTEM, DEFAULT_TEMPLATE, null, null, true));
    }

    public Prompt update(String systemPrompt, String userTemplate, String updatedBy) {
        validate(systemPrompt, userTemplate);
        AiPrompt prompt = repository.findById(AiPrompt.PAIRING)
                .orElseGet(() -> new AiPrompt(AiPrompt.PAIRING, systemPrompt.trim(), userTemplate.trim(), updatedBy));
        prompt.update(systemPrompt.trim(), userTemplate.trim(), updatedBy);
        repository.save(prompt);
        return current();
    }

    public Prompt reset() {
        if (repository.existsById(AiPrompt.PAIRING)) {
            repository.deleteById(AiPrompt.PAIRING);
        }
        return current();
    }

    public void validate(String systemPrompt, String userTemplate) {
        if (systemPrompt == null || systemPrompt.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "시스템 프롬프트를 입력하세요.");
        }
        if (userTemplate == null || userTemplate.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "질문 템플릿을 입력하세요.");
        }
        if (systemPrompt.length() > 2000 || userTemplate.length() > 4000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "시스템 프롬프트는 2000자, 질문 템플릿은 4000자까지 쓸 수 있어요.");
        }
        if (!userTemplate.contains("{candidates}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "질문 템플릿에 {candidates}가 꼭 있어야 해요. 없으면 AI가 목록 밖의 이름을 골라서 추천이 버려져요.");
        }
        if (!userTemplate.contains("{question}") && !userTemplate.contains("{subject}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "질문 템플릿에 {question}이나 {subject} 중 하나는 있어야 해요.");
        }
    }

    /** 템플릿의 자리표시자를 채우고 응답 형식 안내를 붙인 최종 질문 */
    public String render(String userTemplate, String question, String subject, List<String> candidates) {
        return userTemplate
                .replace("{question}", question)
                .replace("{subject}", subject)
                .replace("{candidates}", String.join(", ", candidates))
                + RESPONSE_FORMAT;
    }
}
