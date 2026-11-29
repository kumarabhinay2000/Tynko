package com.urlshorter.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String eventType,
        String outcome,
        Long actorId,
        String actorUsername,
        String targetType,
        String targetId,
        String ipAddress,
        String requestId,
        String details,
        Instant createdAt
) {
}
