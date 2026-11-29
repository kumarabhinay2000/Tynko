package com.urlshorter.dto;

import jakarta.validation.constraints.Size;
import java.time.Instant;

public record UpdateShortUrlRequest(
        @Size(max = 2048, message = "URL must not exceed 2048 characters.")
        String originalUrl,

        Instant expiresAt,

        Boolean clearExpiration
) {
}
