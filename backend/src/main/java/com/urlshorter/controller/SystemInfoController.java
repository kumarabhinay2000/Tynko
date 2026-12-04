package com.urlshorter.controller;

import com.urlshorter.dto.SystemInfoResponse;
import com.urlshorter.service.AiLinkService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemInfoController {

    private static final int MAX_URL_LENGTH = 2048;
    private static final int SLUG_MIN_LENGTH = 3;
    private static final int SLUG_MAX_LENGTH = 32;
    private static final int USERNAME_MIN_LENGTH = 3;
    private static final int PASSWORD_MIN_LENGTH = 8;

    private final AiLinkService aiLinkService;
    private final String applicationName;
    private final long aiRequestsPerMinute;
    private final long shortenRequestsPerMinute;
    private final long redirectRequestsPerMinute;
    private final String googleClientId;

    public SystemInfoController(
            AiLinkService aiLinkService,
            @Value("${spring.application.name:url-shorter-backend}") String applicationName,
            @Value("${app.rate-limit.ai-requests-per-minute:20}") long aiRequestsPerMinute,
            @Value("${app.rate-limit.shorten-requests-per-minute:40}") long shortenRequestsPerMinute,
            @Value("${app.rate-limit.redirect-requests-per-minute:240}") long redirectRequestsPerMinute,
            @Value("${app.security.google-client-id:}") String googleClientId) {
        this.aiLinkService = aiLinkService;
        this.applicationName = applicationName;
        this.aiRequestsPerMinute = aiRequestsPerMinute;
        this.shortenRequestsPerMinute = shortenRequestsPerMinute;
        this.redirectRequestsPerMinute = redirectRequestsPerMinute;
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
    }

    @GetMapping("/info")
    public SystemInfoResponse info() {
        boolean googleEnabled = !googleClientId.isEmpty();
        return new SystemInfoResponse(
                applicationName,
                MAX_URL_LENGTH,
                SLUG_MIN_LENGTH,
                SLUG_MAX_LENGTH,
                USERNAME_MIN_LENGTH,
                PASSWORD_MIN_LENGTH,
                aiRequestsPerMinute,
                shortenRequestsPerMinute,
                redirectRequestsPerMinute,
                googleEnabled,
                googleEnabled ? googleClientId : null,
                aiLinkService.getStatus()
        );
    }
}
