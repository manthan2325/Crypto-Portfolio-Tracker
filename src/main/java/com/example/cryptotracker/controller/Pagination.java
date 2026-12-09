package com.example.cryptotracker.controller;

import com.example.cryptotracker.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

final class Pagination {
    private Pagination() {}

    static PageRequest of(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("page must be nonnegative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size, sort);
    }
}
