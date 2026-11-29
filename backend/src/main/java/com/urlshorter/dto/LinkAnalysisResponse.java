package com.urlshorter.dto;

import java.util.List;

public record LinkAnalysisResponse(
        String url,
        String title,
        String summary,
        String category,
        List<String> tags,
        List<String> suggestedSlugs,
        String safetyStatus,
        String safetyReason
) {
}
