package com.urlshorter.dto;

import java.util.List;

public record PagedAuditResponse(
        List<AuditLogResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<String> availableEventTypes
) {
}
