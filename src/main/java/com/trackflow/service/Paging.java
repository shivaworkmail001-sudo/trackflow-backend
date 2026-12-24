package com.trackflow.service;

import com.trackflow.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

final class Paging {

    private static final Set<String> SORT_FIELDS =
            Set.of("createdAt", "updatedAt", "orderNumber", "customerName", "status");

    static final Set<String> PRODUCT_SORT_FIELDS = Set.of("name", "sku", "createdAt");

    private Paging() {
    }

    static Pageable of(int page, int size, String sort) {
        return of(page, size, sort, SORT_FIELDS);
    }

    /** sort has the form "field,asc" or "field,desc". */
    static Pageable of(int page, int size, String sort, Set<String> allowedFields) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100) {
            throw ApiException.badRequest("page must be 0 or more and size must be between 1 and 100");
        }
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || !allowedFields.contains(parts[0])) {
            throw ApiException.badRequest("sort must be one of " + allowedFields + ", optionally followed by ,asc or ,desc");
        }
        Sort.Direction direction = parts.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromOptionalString(parts[1])
                .orElseThrow(() -> ApiException.badRequest("sort direction must be asc or desc"));
        // id as a second key keeps the page order stable
        return PageRequest.of(page, size, Sort.by(direction, parts[0]).and(Sort.by(direction, "id")));
    }
}
