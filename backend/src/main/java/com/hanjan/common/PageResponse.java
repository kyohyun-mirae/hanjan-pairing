package com.hanjan.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * 목록 API 공통 페이징 응답
 *  content: 이 페이지의 항목, page: 지금 페이지(0부터), size: 한 페이지 개수,
 *  totalElements: 전체 개수, totalPages: 전체 페이지 수, last: 마지막 페이지인지
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages, boolean last) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(), page.isLast());
    }
}
