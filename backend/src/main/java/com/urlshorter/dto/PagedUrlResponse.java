package com.urlshorter.dto;

import java.util.List;

public record PagedUrlResponse(
        List<ShortUrlResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
