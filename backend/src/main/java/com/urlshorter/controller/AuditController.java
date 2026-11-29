package com.urlshorter.controller;

import com.urlshorter.dto.PagedAuditResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.service.AuditService;
import com.urlshorter.service.CurrentUserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@SecurityRequirement(name = "bearerAuth")
public class AuditController {

    private final AuditService auditService;
    private final CurrentUserService currentUserService;

    public AuditController(AuditService auditService, CurrentUserService currentUserService) {
        this.auditService = auditService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public PagedAuditResponse listRecentAuditEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String eventType) {
        AppUser owner = currentUserService.requireCurrentUser();
        return auditService.getRecentForUser(owner, page, size, eventType);
    }
}
