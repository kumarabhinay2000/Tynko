package com.urlshorter.dto;

import java.util.List;

public record AiChatResponse(
        String reply,
        List<ShortUrlResponse> relatedLinks
) {
}
