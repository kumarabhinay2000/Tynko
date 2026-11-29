package com.urlshorter.service;

import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Spring AI @Tool callbacks scoped strictly to the authenticated user's owned links.
 */
public class LinkAssistantTools {

    private static final Logger log = LoggerFactory.getLogger(LinkAssistantTools.class);
    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("AUDIT");

    private final AppUser owner;
    private final String requestBaseUrl;
    private final ShortUrlService shortUrlService;
    private final AiLinkService aiLinkService;
    private final ShortUrlRepository repository;
    private final ShortUrlMapper mapper;
    private final Map<String, ShortUrlResponse> touchedLinks = new LinkedHashMap<>();

    public LinkAssistantTools(
            AppUser owner,
            String requestBaseUrl,
            ShortUrlService shortUrlService,
            AiLinkService aiLinkService,
            ShortUrlRepository repository,
            ShortUrlMapper mapper) {
        this.owner = owner;
        this.requestBaseUrl = requestBaseUrl;
        this.shortUrlService = shortUrlService;
        this.aiLinkService = aiLinkService;
        this.repository = repository;
        this.mapper = mapper;
    }

    @Tool(description = "Shorten a long http/https URL and optionally assign a custom slug (3-32 chars).")
    public ShortUrlResponse shortenUrl(
            @ToolParam(description = "Full URL starting with http:// or https://") String originalUrl,
            @ToolParam(description = "Optional custom slug, or empty for an auto-generated code", required = false)
                    String customSlug) {
        log.info("AI tool invoked: shortenUrl ownerId={} customSlug={}", owner.getId(), customSlug);
        AUDIT_LOG.info("event=AI_TOOL_CALL outcome=SUCCESS actorId={} actor={} targetType=TOOL targetId=shortenUrl details={}",
                owner.getId(), owner.getUsername(), customSlug);
        ShortUrlResponse created = shortUrlService.createShortUrl(
                owner, originalUrl, customSlug, true, null, requestBaseUrl);
        touchedLinks.put(created.shortCode(), created);
        return created;
    }

    @Tool(description = "Search your saved shortened URLs using semantic similarity and keyword matching.")
    public List<ShortUrlResponse> searchSavedLinks(
            @ToolParam(description = "Topic, keyword, or natural-language description to search for") String query) {
        log.info("AI tool invoked: searchSavedLinks ownerId={} query={}", owner.getId(), query);
        AUDIT_LOG.info("event=AI_TOOL_CALL outcome=SUCCESS actorId={} actor={} targetType=TOOL targetId=searchSavedLinks",
                owner.getId(), owner.getUsername());
        List<ShortUrlResponse> results = aiLinkService.findRelevantLinks(owner.getId(), query, 5).stream()
                .map(entity -> mapper.toResponse(entity, requestBaseUrl))
                .toList();
        results.forEach(item -> touchedLinks.put(item.shortCode(), item));
        return results;
    }

    @Tool(description = "Get your top most-clicked shortened URLs with click counts and summaries.")
    public List<ShortUrlResponse> getTopClickedLinks() {
        log.info("AI tool invoked: getTopClickedLinks ownerId={}", owner.getId());
        AUDIT_LOG.info("event=AI_TOOL_CALL outcome=SUCCESS actorId={} actor={} targetType=TOOL targetId=getTopClickedLinks",
                owner.getId(), owner.getUsername());
        List<ShortUrlResponse> results = repository
                .findTop10ByOwnerIdOrderByClickCountDescCreatedAtDesc(owner.getId()).stream()
                .limit(5)
                .map(entity -> mapper.toResponse(entity, requestBaseUrl))
                .toList();
        results.forEach(item -> touchedLinks.put(item.shortCode(), item));
        return results;
    }

    @Tool(description = "Get full details and click stats for one of your short codes.")
    public ShortUrlResponse getLinkDetails(
            @ToolParam(description = "Short code or slug without leading slash") String shortCode) {
        log.info("AI tool invoked: getLinkDetails ownerId={} shortCode={}", owner.getId(), shortCode);
        AUDIT_LOG.info("event=AI_TOOL_CALL outcome=SUCCESS actorId={} actor={} targetType=TOOL targetId=getLinkDetails details={}",
                owner.getId(), owner.getUsername(), shortCode);
        ShortUrl entity = repository.findByShortCode(shortCode.trim()).orElse(null);
        if (entity == null || entity.getOwner() == null || !entity.getOwner().getId().equals(owner.getId())) {
            return null;
        }
        ShortUrlResponse response = mapper.toResponse(entity, requestBaseUrl);
        touchedLinks.put(response.shortCode(), response);
        return response;
    }

    public List<ShortUrlResponse> getRelatedLinks() {
        return new ArrayList<>(touchedLinks.values());
    }
}
