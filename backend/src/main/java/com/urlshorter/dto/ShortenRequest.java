package com.urlshorter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ShortenRequest(
        @NotBlank(message = "Please enter a URL to shorten.")
        @Size(max = 2048, message = "URL must not exceed 2048 characters.")
        String originalUrl,

        @Size(max = 32, message = "Custom slug must not exceed 32 characters.")
        String customSlug,

        Boolean enrichWithAi,

        Instant expiresAt
) {
}
