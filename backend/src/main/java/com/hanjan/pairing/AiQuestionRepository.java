package com.hanjan.pairing;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** ai_question 테이블 (AI 질문 기록) */
public interface AiQuestionRepository extends JpaRepository<AiQuestion, Long> {

    List<AiQuestion> findByKindAndSubjectOrderByIdDesc(PairingKind kind, String subject, Pageable pageable);

    long countByKindAndSubject(PairingKind kind, String subject);
}
