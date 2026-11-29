package com.urlshorter.service;

public record ShortUrlCreatedEvent(Long shortUrlId, String requestBaseUrl) {
}
