package com.urlshorter.dto;

import java.util.List;

public record RagAskResponse(
        String answer,
        List<ShortUrlResponse> sources
) {
}
