package com.urlshorter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnalyzeUrlRequest(
        @NotBlank(message = "Please enter a URL to analyze.")
        @Size(max = 2048, message = "URL must not exceed 2048 characters.")
        String originalUrl
) {
}
