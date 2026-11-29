package com.urlshorter.dto;

public record AiStatusResponse(
        boolean aiEnabled,
        boolean vectorStoreAvailable,
        String chatProvider,
        String embeddingProvider,
        String chatModel,
        String embeddingModel,
        String message
) {
}
