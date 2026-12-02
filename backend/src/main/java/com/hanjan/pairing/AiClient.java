package com.hanjan.pairing;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hanjan.common.ApiException;

/**
 * OpenAI(GPT) 호출 — Chat Completions API (POST {base-url}/chat/completions)
 *  - API 키는 backend/.env 의 OPENAI_API_KEY 에서 읽음. 서버에만 있고 프론트로는 절대 나가지 않음
 *  - 후보 목록을 프롬프트에 넣고, 응답에서 목록에 없는 이름은 버림 → "목록에서만 고르는" 추천
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    /** AI에게 보낸 질문과 받은 원문까지 담은 결과 (관리자 테스트 화면에서 보여줌) */
    public record AiResult(List<PairingItem> items, String systemPrompt, String userPrompt, String rawResponse) {}

    private final String apiKey;
    private final String model;
    private final String reasoningEffort;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiClient(@Value("${app.ai.api-key:}") String apiKey,
                    @Value("${app.ai.model:gpt-6-luna}") String model,
                    @Value("${app.ai.reasoning-effort:}") String reasoningEffort,
                    @Value("${app.ai.base-url:https://api.openai.com/v1}") String baseUrl,
                    @Value("${app.ai.timeout-seconds:40}") int timeoutSeconds,
                    ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "gpt-6-luna" : model.trim();
        this.reasoningEffort = reasoningEffort == null ? "" : reasoningEffort.trim();
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        log.info("AI 설정: 모델 {}, API 키 {}", this.model, isAvailable() ? "설정됨" : "없음 (.env의 OPENAI_API_KEY)");
    }

    public boolean isAvailable() {
        return !apiKey.isBlank();
    }

    public String getModel() {
        return model;
    }

    /**
     * @param systemPrompt AI 역할 설명
     * @param userPrompt   자리표시자를 채운 최종 질문 (PromptService.render 결과)
     * @param candidates   고를 수 있는 이름 목록 — 응답에서 이 안에 있는 것만 남김
     */
    public AiResult recommend(String systemPrompt, String userPrompt, List<String> candidates) {
        if (!isAvailable()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI 키가 설정되지 않았어요. backend/.env 파일의 OPENAI_API_KEY에 키를 넣고 백엔드를 다시 켜세요.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));
        if (!reasoningEffort.isBlank()) {
            body.put("reasoning_effort", reasoningEffort);
        }

        String text;
        try {
            JsonNode response = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            text = response == null ? "" : response.path("choices").path(0).path("message").path("content").asText("");
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("OpenAI 오류 {}: {}", status, e.getResponseBodyAsString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, switch (status) {
                case 401 -> "AI 키가 올바르지 않아요. backend/.env의 OPENAI_API_KEY를 확인하세요.";
                case 404 -> "AI 모델 '" + model + "'을 찾을 수 없어요. backend/.env의 OPENAI_MODEL을 확인하세요.";
                case 429 -> "AI 사용량 한도에 걸렸어요. 잠시 후 다시 시도하거나 OpenAI 결제 한도를 확인하세요.";
                case 400 -> "AI 요청 형식이 맞지 않아요. 모델이 추론 강도를 지원하지 않으면 .env의 OPENAI_REASONING_EFFORT를 비워 보세요.";
                default -> "AI 서버에서 오류가 났어요 (" + status + "). 잠시 후 다시 시도하세요.";
            });
        } catch (ResourceAccessException e) {
            log.warn("OpenAI 연결 실패: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI 서버에 연결하지 못했거나 응답이 너무 늦어요. 잠시 후 다시 시도하세요.");
        }

        List<PairingItem> items = parseItems(text, candidates);
        return new AiResult(items, systemPrompt, userPrompt, text);
    }

    /** 응답 텍스트에서 JSON 부분만 꺼내 파싱하고, 후보에 없는 이름·중복은 버림 */
    List<PairingItem> parseItems(String text, List<String> candidates) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) return List.of();
        JsonNode items;
        try {
            items = objectMapper.readTree(text.substring(start, end + 1)).path("items");
        } catch (Exception e) {
            log.warn("AI 응답을 JSON으로 읽지 못했어요: {}", text);
            return List.of();
        }
        Set<String> allowed = new HashSet<>(candidates);
        Set<String> seen = new HashSet<>();
        List<PairingItem> result = new ArrayList<>();
        for (JsonNode item : items) {
            String name = item.path("name").asText("").trim();
            if (!allowed.contains(name) || !seen.add(name)) continue;
            String reason = item.path("reason").asText("").trim();
            result.add(new PairingItem(name, reason.length() > 80 ? reason.substring(0, 80) : reason));
            if (result.size() == 3) break;
        }
        return result;
    }
}
