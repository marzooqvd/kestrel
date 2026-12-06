package com.example.shop.common.web;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<List<E>, List<T>> mapper) {
        return new PageResponse<>(mapper.apply(page.getContent()), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    public static Pageable pageable(Integer page, Integer size, int defaultSize, Sort sort) {
        return PageRequest.of(page == null ? 0 : Math.max(page, 0), size == null ? defaultSize : Math.clamp(size, 1, 100), sort);
    }
}
