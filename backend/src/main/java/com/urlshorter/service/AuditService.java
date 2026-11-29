package com.urlshorter.service;

import com.urlshorter.config.RequestIdFilter;
import com.urlshorter.dto.AuditLogResponse;
import com.urlshorter.dto.PagedAuditResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.AuditLog;
import com.urlshorter.repository.AuditLogRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Persists structured security and lifecycle audit events to PostgreSQL and the dedicated AUDIT logger.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("AUDIT");

    private final AuditLogRepository auditLogRepository;
    private final MeterRegistry meterRegistry;

    public AuditService(AuditLogRepository auditLogRepository, MeterRegistry meterRegistry) {
        this.auditLogRepository = auditLogRepository;
        this.meterRegistry = meterRegistry;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            String eventType,
            String outcome,
            Long actorId,
            String actorUsername,
            String targetType,
            String targetId,
            String ipAddress,
            String details) {
        String safeEvent = truncate(nonBlank(eventType, "UNKNOWN"), 64);
        String safeOutcome = truncate(nonBlank(outcome, "UNKNOWN"), 32);
        String safeActor = truncate(actorUsername, 120);
        String safeTargetType = truncate(targetType, 64);
        String safeTargetId = truncate(targetId, 128);
        String safeIp = truncate(resolveIpAddress(ipAddress), 64);
        String requestId = truncate(nonBlank(MDC.get(RequestIdFilter.MDC_KEY), "system"), 64);
        String safeDetails = truncate(details, 500);

        AUDIT_LOG.info("event={} outcome={} actorId={} actor={} targetType={} targetId={} ip={} details={}",
                safeEvent, safeOutcome, actorId, safeActor, safeTargetType, safeTargetId, safeIp, safeDetails);
        meterRegistry.counter("urlshorter.audit.events", "event", safeEvent, "outcome", safeOutcome).increment();

        try {
            auditLogRepository.save(new AuditLog(
                    safeEvent,
                    safeOutcome,
                    actorId,
                    safeActor,
                    safeTargetType,
                    safeTargetId,
                    safeIp,
                    requestId,
                    safeDetails
            ));
        } catch (RuntimeException ex) {
            log.warn("Failed to persist audit event {}: {}", safeEvent, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public PagedAuditResponse getRecentForUser(AppUser user, int page, int size) {
        return getRecentForUser(user, page, size, null);
    }

    @Transactional(readOnly = true)
    public PagedAuditResponse getRecentForUser(AppUser user, int page, int size, String eventType) {
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, 50);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        String trimmedType = eventType == null ? null : eventType.trim();
        Page<AuditLog> result = (trimmedType == null || trimmedType.isEmpty())
                ? auditLogRepository.findAllByActorIdOrderByCreatedAtDescIdDesc(user.getId(), pageable)
                : auditLogRepository.findAllByActorIdAndEventTypeOrderByCreatedAtDescIdDesc(
                        user.getId(), trimmedType, pageable);
        List<String> eventTypes = auditLogRepository.findDistinctEventTypesByActorId(user.getId());
        List<AuditLogResponse> items = result.getContent().stream()
                .map(entry -> new AuditLogResponse(
                        entry.getId(),
                        entry.getEventType(),
                        entry.getOutcome(),
                        entry.getActorId(),
                        entry.getActorUsername(),
                        entry.getTargetType(),
                        entry.getTargetId(),
                        entry.getIpAddress(),
                        entry.getRequestId(),
                        entry.getDetails(),
                        entry.getCreatedAt()))
                .toList();
        return new PagedAuditResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                eventTypes
        );
    }

    private String resolveIpAddress(String explicitIp) {
        if (explicitIp != null && !explicitIp.isBlank()) {
            return explicitIp;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            return request.getRemoteAddr();
        }
        return "system";
    }

    private String nonBlank(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String normalized = value.replaceAll("[\\r\\n]+", " ").trim();
        return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
    }
}
