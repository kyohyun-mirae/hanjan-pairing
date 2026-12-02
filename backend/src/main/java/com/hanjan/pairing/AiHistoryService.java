package com.hanjan.pairing;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hanjan.pairing.PairingDtos.HistoryAnswer;
import com.hanjan.pairing.PairingDtos.HistoryEntry;
import com.hanjan.pairing.PairingDtos.HistoryResponse;

/** AI 질문·답변 기록 저장과 조회 (ai_question, ai_answer) */
@Service
public class AiHistoryService {

    private static final Logger log = LoggerFactory.getLogger(AiHistoryService.class);
    private static final int MAX_ENTRIES = 30;

    private final AiQuestionRepository repository;

    public AiHistoryService(AiQuestionRepository repository) {
        this.repository = repository;
    }

    /** AI가 답하면 기록. 기록 저장에 실패해도 추천 응답은 그대로 나가게 함 (save 자체가 트랜잭션) */
    public void record(PairingKind kind, String subject, boolean refresh, String model, List<PairingItem> items) {
        try {
            repository.save(new AiQuestion(kind, subject, refresh, model, items));
        } catch (RuntimeException e) {
            log.warn("AI 기록 저장 실패 ({} {}): {}", kind, subject, e.getMessage());
        }
    }

    /** 이 항목에 대해 AI가 답했던 기록 (최근 것부터 최대 30건) */
    @Transactional(readOnly = true)
    public HistoryResponse find(PairingKind kind, String subject) {
        List<HistoryEntry> entries = repository
                .findByKindAndSubjectOrderByIdDesc(kind, subject, PageRequest.of(0, MAX_ENTRIES)).stream()
                .map(q -> new HistoryEntry(q.getId(), q.getAskedAt(), q.isRefresh(), q.getModel(),
                        q.getAnswers().stream()
                                .map(a -> new HistoryAnswer(a.getItem(), a.getReason(),
                                        kind == PairingKind.FOOD ? a.getItem() + "|" + subject : subject + "|" + a.getItem()))
                                .toList()))
                .toList();
        return new HistoryResponse(kind, subject, repository.countByKindAndSubject(kind, subject), entries);
    }
}
