package com.hanjan.board;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * post 테이블. 목록은 페이징 (기획서 5장 '인기글·랭킹: 집계 쿼리와 페이징')
 * Pageable을 넘기면 Spring Data가 LIMIT/OFFSET 쿼리와 전체 개수(COUNT) 쿼리를 같이 만들어 줌
 */
public interface PostRepository extends JpaRepository<Post, Long> {

    /** 전체글: 최신순 */
    Page<Post> findAllByOrderByIdDesc(Pageable pageable);

    /** 개념글: 추천 수가 기준 이상인 글, 최신순 */
    Page<Post> findByUpCountGreaterThanEqualOrderByIdDesc(int upCount, Pageable pageable);
}
