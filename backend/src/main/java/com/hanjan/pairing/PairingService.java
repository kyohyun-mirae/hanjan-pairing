package com.hanjan.pairing;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.hanjan.catalog.CatalogRepository;
import com.hanjan.cocktail.CocktailRepository;
import com.hanjan.common.ApiException;
import com.hanjan.pairing.AiClient.AiResult;
import com.hanjan.pairing.PairingDtos.LikeResponse;
import com.hanjan.pairing.PairingDtos.RankItem;
import com.hanjan.pairing.PairingDtos.RecommendItem;
import com.hanjan.pairing.PairingDtos.RecommendResponse;

/**
 * 페어링 추천 흐름 — AI가 추천
 *  1) 전에 AI가 추천해 저장한 결과가 있으면 바로 응답      → source = CACHE (AI를 다시 부르지 않아 빠르고 비용 없음)
 *  2) 없으면 GPT가 반대쪽 목록 안에서 골라 저장 후 응답    → source = AI
 *  3) AI 키가 없거나 호출이 실패하면 기본 조합으로 대신   → source = SEED (+ notice로 이유 안내)
 *     기본 조합은 AI를 쓸 수 있게 되면 다음 요청 때 AI 결과로 바뀜
 *  "다시 추천"(refresh): 저장된 결과를 무시하고 AI를 다시 부름. 지난 추천은 후보에서 빼서 새 조합이 나오게 하고,
 *     새 결과로 저장된 추천을 바꿈 (실패하면 기존 결과는 그대로 둠)
 * 저장은 H2의 pairing 테이블, 좋아요는 pairing_like 테이블.
 * AI가 답한 내용은 ai_question / ai_answer 테이블에도 따로 쌓아서 지난 추천을 언제든 볼 수 있음 (AiHistoryService)
 * AI 호출은 몇 초 걸려서 메서드 전체를 트랜잭션으로 묶지 않음 (저장할 때만 짧게)
 */
@Service
public class PairingService {

    private static final Logger log = LoggerFactory.getLogger(PairingService.class);

    private final CatalogRepository catalogRepository;
    private final CocktailRepository cocktailRepository;
    private final PairingRepository pairingRepository;
    private final SeedPairings seedPairings;
    private final LikeRepository likeRepository;
    private final AiClient aiClient;
    private final PromptService promptService;
    private final AiHistoryService historyService;

    public PairingService(CatalogRepository catalogRepository, CocktailRepository cocktailRepository,
                          PairingRepository pairingRepository, SeedPairings seedPairings,
                          LikeRepository likeRepository, AiClient aiClient, PromptService promptService,
                          AiHistoryService historyService) {
        this.catalogRepository = catalogRepository;
        this.cocktailRepository = cocktailRepository;
        this.pairingRepository = pairingRepository;
        this.seedPairings = seedPairings;
        this.likeRepository = likeRepository;
        this.aiClient = aiClient;
        this.promptService = promptService;
        this.historyService = historyService;
    }

    public RecommendResponse recommend(PairingKind kind, String subjectRaw, String clientId, boolean refresh) {
        String subject = subjectRaw.trim();
        validateSubject(kind, subject);

        List<Pairing> cached = pairingRepository.findByKindAndSubjectOrderByIdAsc(kind, subject);

        // 다시 추천: 지난 추천을 빼고 AI에게 새로 물어봄
        if (refresh) {
            if (!aiClient.isAvailable()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "AI 키가 설정되지 않아 다시 추천받을 수 없어요. (backend/.env의 OPENAI_API_KEY)");
            }
            List<String> previous = cached.stream().map(Pairing::getItem).toList();
            AiResult result = askAi(kind, subject, null, previous);   // 실패하면 예외 → 기존 결과는 그대로
            historyService.record(kind, subject, true, aiClient.getModel(), result.items());
            if (!cached.isEmpty()) {
                pairingRepository.deleteAll(cached);
            }
            return response(kind, subject, "AI", null, save(kind, subject, result.items(), "AI"), clientId);
        }

        boolean cachedByAi = cached.stream().anyMatch(p -> "AI".equals(p.getSource()));

        // 1) AI 결과가 저장돼 있으면 그대로
        if (cachedByAi) {
            return response(kind, subject, "CACHE", null, cached, clientId);
        }

        // 2) AI에게 물어보기
        String notice;
        if (aiClient.isAvailable()) {
            try {
                AiResult result = askAi(kind, subject, null, List.of());
                historyService.record(kind, subject, false, aiClient.getModel(), result.items());
                if (!cached.isEmpty()) {
                    pairingRepository.deleteAll(cached);   // 예전에 대신 넣어 둔 기본 조합은 AI 결과로 교체
                }
                return response(kind, subject, "AI", null, save(kind, subject, result.items(), "AI"), clientId);
            } catch (ApiException e) {
                log.warn("AI 추천 실패 ({} {}): {}", kind, subject, e.getMessage());
                notice = "AI 추천을 받지 못해 기본 조합을 보여드려요. " + e.getMessage();
            }
        } else {
            notice = "AI 키가 설정되지 않아 기본 조합을 보여드려요. (backend/.env의 OPENAI_API_KEY)";
        }

        // 3) 기본 조합으로 대신
        if (!cached.isEmpty()) {
            return response(kind, subject, "SEED", notice, cached, clientId);
        }
        List<PairingItem> seed = seedPairings.find(kind, subject).orElse(null);
        if (seed == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    notice.replace("기본 조합을 보여드려요.", "추천을 만들지 못했어요.")
                            + " 이 항목은 기본 조합도 없어요.");
        }
        return response(kind, subject, "SEED", notice, save(kind, subject, seed, "SEED"), clientId);
    }

    /**
     * 프롬프트를 채워 AI에게 질문.
     * @param draft   저장 전 프롬프트로 테스트할 때 (관리자 화면), 평소엔 null
     * @param exclude 후보에서 뺄 이름 (다시 추천할 때 지난 추천)
     */
    AiResult askAi(PairingKind kind, String subject, PromptService.Prompt draft, List<String> exclude) {
        PromptService.Prompt prompt = draft != null ? draft : promptService.current();
        String question = switch (kind) {
            case DRINK -> "술 \"" + subject + "\"에 어울리는 안주";
            case FOOD -> "안주 \"" + subject + "\"에 어울리는 술";
            case COCKTAIL -> "칵테일 \"" + subject + "\"에 어울리는 안주";
        };
        List<String> candidates = kind == PairingKind.FOOD ? catalogRepository.drinkNames() : catalogRepository.foodNames();
        String template = prompt.userTemplate();
        if (!exclude.isEmpty()) {
            candidates = candidates.stream().filter(c -> !exclude.contains(c)).toList();
            template = template + "\n\n[다시 추천] 지난번에 " + String.join(", ", exclude)
                    + "을(를) 추천했어요. 이번에는 겹치지 않는 다른 조합으로 골라 주세요.";
        }
        String userPrompt = promptService.render(template, question, subject, candidates);
        AiResult result = aiClient.recommend(prompt.systemPrompt(), userPrompt, candidates);
        if (result.items().isEmpty() && draft == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI가 목록 안에서 고른 결과가 없어요.");
        }
        return result;
    }

    /** 이 항목에 대해 AI가 답했던 기록 (다시 추천으로 바뀐 예전 결과 포함) */
    public PairingDtos.HistoryResponse history(PairingKind kind, String subjectRaw) {
        String subject = subjectRaw == null ? "" : subjectRaw.trim();
        validateSubject(kind, subject);
        return historyService.find(kind, subject);
    }

    /** 관리자 테스트: 저장하지 않고 AI 결과만 돌려줌 */
    public AiResult testPrompt(PairingKind kind, String subjectRaw, String systemPrompt, String userTemplate) {
        String subject = subjectRaw == null ? "" : subjectRaw.trim();
        validateSubject(kind, subject);
        promptService.validate(systemPrompt, userTemplate);
        return askAi(kind, subject, new PromptService.Prompt(systemPrompt, userTemplate, null, null, false), List.of());
    }

    private RecommendResponse response(PairingKind kind, String subject, String source, String notice,
                                       List<Pairing> pairings, String clientId) {
        String client = clientKey(clientId);
        List<RecommendItem> items = pairings.stream()
                .map(p -> new RecommendItem(p.getItem(), p.getReason(), p.pairKey(),
                        (int) likeRepository.countByPairKey(p.pairKey()),
                        likeRepository.existsByPairKeyAndClientId(p.pairKey(), client)))
                .toList();
        return new RecommendResponse(kind, subject, source, notice, items);
    }

    /** pairing 테이블에 저장. 같은 항목을 거의 동시에 처음 고른 경우(UNIQUE 충돌)는 먼저 저장된 것을 씀 */
    private List<Pairing> save(PairingKind kind, String subject, List<PairingItem> items, String source) {
        try {
            return pairingRepository.saveAll(items.stream()
                    .map(i -> new Pairing(kind, subject, i.name(), i.reason(), source))
                    .toList());
        } catch (DataIntegrityViolationException e) {
            return pairingRepository.findByKindAndSubjectOrderByIdAsc(kind, subject);
        }
    }

    private static String clientKey(String clientId) {
        String c = clientId == null || clientId.isBlank() ? "anonymous" : clientId.trim();
        return c.length() > 64 ? c.substring(0, 64) : c;
    }

    private void validateSubject(PairingKind kind, String subject) {
        if (kind == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "무엇을 골랐는지 알려주세요.");
        }
        boolean exists = switch (kind) {
            case DRINK -> catalogRepository.existsDrink(subject);
            case FOOD -> catalogRepository.existsFood(subject);
            case COCKTAIL -> cocktailRepository.existsByName(subject);
        };
        if (!exists) {
            throw new ApiException(HttpStatus.NOT_FOUND, "목록에 없는 항목이에요: " + subject);
        }
    }

    // ------------------------------------------------------------
    // 관리자: 저장된 추천 결과 관리 (프롬프트를 바꾼 뒤 비우면 새 프롬프트로 다시 추천됨)
    // ------------------------------------------------------------

    public long clearAll() {
        long count = pairingRepository.count();
        pairingRepository.deleteAllInBatch();
        return count;
    }

    public long clear(PairingKind kind) {
        List<Pairing> rows = pairingRepository.findByKind(kind);
        pairingRepository.deleteAll(rows);
        return rows.size();
    }

    public long clear(PairingKind kind, String subject) {
        List<Pairing> rows = pairingRepository.findByKindAndSubjectOrderByIdAsc(kind, subject);
        pairingRepository.deleteAll(rows);
        return rows.size();
    }

    // ------------------------------------------------------------
    // 좋아요·랭킹
    // ------------------------------------------------------------

    public LikeResponse toggleLike(String pairKey, String clientId) {
        if (!pairKey.contains("|")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "조합 정보가 올바르지 않아요.");
        }
        if (pairKey.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "조합 정보가 너무 길어요.");
        }
        String client = clientKey(clientId);
        boolean liked;
        var existing = likeRepository.findByPairKeyAndClientId(pairKey, client);
        if (existing.isPresent()) {
            likeRepository.delete(existing.get());   // 이미 눌렀으면 취소
            liked = false;
        } else {
            try {
                likeRepository.saveAndFlush(new PairingLike(pairKey, client));
            } catch (DataIntegrityViolationException e) {
                // 두 번 빠르게 누른 경우: 이미 저장돼 있으니 눌린 상태로 봄
            }
            liked = true;
        }
        return new LikeResponse(pairKey, (int) likeRepository.countByPairKey(pairKey), liked);
    }

    public List<RankItem> ranking() {
        return likeRepository.findRanking(PageRequest.of(0, 6)).stream()
                .map(r -> {
                    String[] parts = r.getPairKey().split("\\|", 2);
                    return new RankItem(parts[0], parts.length > 1 ? parts[1] : "", r.getLikes().intValue());
                })
                .toList();
    }
}
