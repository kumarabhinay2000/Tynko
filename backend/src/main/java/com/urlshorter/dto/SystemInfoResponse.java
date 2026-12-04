package com.urlshorter.dto;

public record SystemInfoResponse(
        String serviceName,
        int maxUrlLength,
        int slugMinLength,
        int slugMaxLength,
        int usernameMinLength,
        int passwordMinLength,
        long aiRequestsPerMinute,
        long shortenRequestsPerMinute,
        long redirectRequestsPerMinute,
        boolean googleAuthEnabled,
        String googleClientId,
        AiStatusResponse aiStatus
) {
}
