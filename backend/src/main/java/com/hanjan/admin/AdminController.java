package com.hanjan.admin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.common.AdminPolicy;
import com.hanjan.pairing.AiClient;
import com.hanjan.pairing.AiClient.AiResult;
import com.hanjan.pairing.PairingItem;
import com.hanjan.pairing.PairingKind;
import com.hanjan.pairing.PairingRepository;
import com.hanjan.pairing.PairingService;
import com.hanjan.pairing.PromptService;
import com.hanjan.user.CurrentUser;
import com.hanjan.user.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 관리자 API (app.admin.login-ids의 아이디만, 기본 dongdong)
 *  - AI 프롬프트 조회·수정·테스트·기본값 복원
 *  - 저장된 AI 추천 결과 보기·비우기
 * 게시물·댓글 삭제는 일반 게시판 API(DELETE /api/posts/...)에서 관리자면 남의 글도 지울 수 있음
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminPolicy adminPolicy;
    private final PromptService promptService;
    private final PairingService pairingService;
    private final PairingRepository pairingRepository;
    private final AiClient aiClient;

    public AdminController(AdminPolicy adminPolicy, PromptService promptService, PairingService pairingService,
                           PairingRepository pairingRepository, AiClient aiClient) {
        this.adminPolicy = adminPolicy;
        this.promptService = promptService;
        this.pairingService = pairingService;
        this.pairingRepository = pairingRepository;
        this.aiClient = aiClient;
    }

    // ---------------- 프롬프트 ----------------

    /** aiReady: .env에 키가 있는지, model: 사용 중인 모델 */
    public record PromptResponse(String systemPrompt, String userTemplate, boolean isDefault, LocalDateTime updatedAt,
                                 String updatedBy, String defaultSystemPrompt, String defaultUserTemplate,
                                 boolean aiReady, String model) {}

    /** clearCache: 저장하면서 기존 AI 추천 결과도 비울지 (새 프롬프트로 다시 추천받게) */
    public record PromptRequest(@NotBlank(message = "시스템 프롬프트를 입력하세요.") String systemPrompt,
                                @NotBlank(message = "질문 템플릿을 입력하세요.") String userTemplate,
                                boolean clearCache) {}

    /** 저장하지 않은 프롬프트로 테스트 */
    public record TestRequest(@NotNull(message = "종류를 고르세요.") PairingKind kind,
                              @NotBlank(message = "테스트할 항목을 입력하세요.") String subject,
                              @NotBlank(message = "시스템 프롬프트를 입력하세요.") String systemPrompt,
                              @NotBlank(message = "질문 템플릿을 입력하세요.") String userTemplate) {}

    public record TestResponse(List<PairingItem> items, String userPrompt, String rawResponse, String model) {}

    @GetMapping("/prompt")
    public PromptResponse prompt(@CurrentUser User user) {
        adminPolicy.requireAdmin(user);
        return promptResponse(promptService.current());
    }

    @PutMapping("/prompt")
    public PromptResponse updatePrompt(@CurrentUser User user, @Valid @RequestBody PromptRequest request) {
        adminPolicy.requireAdmin(user);
        PromptService.Prompt saved = promptService.update(request.systemPrompt(), request.userTemplate(), user.getLoginId());
        if (request.clearCache()) {
            pairingService.clearAll();
        }
        return promptResponse(saved);
    }

    @PostMapping("/prompt/reset")
    public PromptResponse resetPrompt(@CurrentUser User user) {
        adminPolicy.requireAdmin(user);
        return promptResponse(promptService.reset());
    }

    @PostMapping("/prompt/test")
    public TestResponse testPrompt(@CurrentUser User user, @Valid @RequestBody TestRequest request) {
        adminPolicy.requireAdmin(user);
        AiResult result = pairingService.testPrompt(request.kind(), request.subject(),
                request.systemPrompt(), request.userTemplate());
        return new TestResponse(result.items(), result.userPrompt(), result.rawResponse(), aiClient.getModel());
    }

    private PromptResponse promptResponse(PromptService.Prompt p) {
        return new PromptResponse(p.systemPrompt(), p.userTemplate(), p.isDefault(), p.updatedAt(), p.updatedBy(),
                PromptService.DEFAULT_SYSTEM, PromptService.DEFAULT_TEMPLATE, aiClient.isAvailable(), aiClient.getModel());
    }

    // ---------------- 저장된 추천 결과 ----------------

    public record PairingRow(Long id, PairingKind kind, String subject, String item, String reason, String source,
                             LocalDateTime createdAt) {}

    public record PairingOverview(long total, long ai, long seed, Map<PairingKind, Long> byKind, List<PairingRow> recent) {}

    @GetMapping("/pairings")
    public PairingOverview pairings(@CurrentUser User user) {
        adminPolicy.requireAdmin(user);
        List<PairingRow> recent = pairingRepository.findTop60ByOrderByIdDesc().stream()
                .map(p -> new PairingRow(p.getId(), p.getKind(), p.getSubject(), p.getItem(), p.getReason(),
                        p.getSource(), p.getCreatedAt()))
                .toList();
        Map<PairingKind, Long> byKind = Map.of(
                PairingKind.DRINK, pairingRepository.countByKind(PairingKind.DRINK),
                PairingKind.FOOD, pairingRepository.countByKind(PairingKind.FOOD),
                PairingKind.COCKTAIL, pairingRepository.countByKind(PairingKind.COCKTAIL));
        return new PairingOverview(pairingRepository.count(), pairingRepository.countBySource("AI"),
                pairingRepository.countBySource("SEED"), byKind, recent);
    }

    /**
     * 저장된 추천 지우기
     *  - kind, subject 둘 다 없으면 전부
     *  - kind만 있으면 그 종류 전부 (DRINK / FOOD / COCKTAIL)
     *  - 둘 다 있으면 그 항목 하나 (예: DRINK, 소주)
     */
    @DeleteMapping("/pairings")
    public Map<String, Long> clearPairings(@CurrentUser User user,
                                           @RequestParam(required = false) PairingKind kind,
                                           @RequestParam(required = false) String subject) {
        adminPolicy.requireAdmin(user);
        long deleted;
        if (kind == null) deleted = pairingService.clearAll();
        else if (subject == null || subject.isBlank()) deleted = pairingService.clear(kind);
        else deleted = pairingService.clear(kind, subject.trim());
        return Map.of("deleted", deleted);
    }
}
