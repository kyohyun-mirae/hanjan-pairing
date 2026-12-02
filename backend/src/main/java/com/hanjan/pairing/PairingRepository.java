package com.hanjan.pairing;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** pairing 테이블 (AI 추천 결과 캐시) */
public interface PairingRepository extends JpaRepository<Pairing, Long> {

    /** 저장된 순서(추천 순서) 그대로 */
    List<Pairing> findByKindAndSubjectOrderByIdAsc(PairingKind kind, String subject);

    /** 관리자 화면: 최근 저장된 추천 */
    List<Pairing> findTop60ByOrderByIdDesc();

    long countBySource(String source);

    long countByKind(PairingKind kind);

    List<Pairing> findByKind(PairingKind kind);
}
