package com.aiworkassistant.common.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Kết quả phân trang chuẩn của API (docs/API.md §1 — Phân trang). */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
