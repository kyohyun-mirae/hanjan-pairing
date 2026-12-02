package com.hanjan.pairing;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class PairingDtos {

    private PairingDtos() {}

    /** refresh: true면 저장된 결과를 쓰지 않고 AI에게 다시 추천받음 (지난 추천은 후보에서 빼고) */
    public record RecommendRequest(
            @NotNull(message = "무엇을 골랐는지 알려주세요.") PairingKind kind,
            @NotBlank(message = "고른 항목이 없어요.") String subject,
            boolean refresh) {}

    /**
     * source: AI(방금 AI가 추천) / CACHE(전에 AI가 추천해 저장된 것) / SEED(AI를 못 써서 기본 조합으로 대신)
     * notice: 기본 조합으로 대신한 이유 등 화면에 보여줄 안내 (없으면 null)
     */
    public record RecommendResponse(PairingKind kind, String subject, String source, String notice,
                                    List<RecommendItem> items) {}

    public record RecommendItem(String name, String reason, String pairKey, int likes, boolean liked) {}

    public record LikeRequest(@NotBlank(message = "조합 정보가 없어요.") String pairKey) {}

    public record LikeResponse(String pairKey, int likes, boolean liked) {}

    public record RankItem(String left, String right, int likes) {}

    /** AI 질문 기록: total은 지금까지 물어본 횟수, entries는 최근 것부터 */
    public record HistoryResponse(PairingKind kind, String subject, long total, List<HistoryEntry> entries) {}

    public record HistoryEntry(Long id, LocalDateTime askedAt, boolean refresh, String model, List<HistoryAnswer> items) {}

    /** pairKey: "술(또는 칵테일)|안주" — 게시글 초안 만들 때 사용 */
    public record HistoryAnswer(String name, String reason, String pairKey) {}
}
