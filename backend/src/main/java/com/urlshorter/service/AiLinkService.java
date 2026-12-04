package com.urlshorter.service;

import com.urlshorter.dto.AiChatResponse;
import com.urlshorter.dto.AiStatusResponse;
import com.urlshorter.dto.LinkAnalysisResponse;
import com.urlshorter.dto.RagAskResponse;
import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.exception.AiUnavailableException;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import com.urlshorter.service.WebPageScraperService.ScrapedPage;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiLinkService {

    private static final Logger log = LoggerFactory.getLogger(AiLinkService.class);
    private static final int DEFAULT_TOP_K = 4;

    private final ObjectProvider<ChatModel> chatModelProvider;
    private final ObjectProvider<EmbeddingModel> embeddingModelProvider;
    private final ObjectProvider<VectorStore> vectorStoreProvider;
    private final ObjectProvider<ShortUrlService> shortUrlServiceProvider;
    private final SessionService sessionService;
    private final ShortUrlRepository repository;
    private final ShortUrlMapper mapper;
    private final WebPageScraperService scraper;
    private final Environment environment;
    private final Retry aiRetry;
    private final CircuitBreaker aiCircuitBreaker;
    private final MeterRegistry meterRegistry;
    private final double similarityThreshold;

    public AiLinkService(
            ObjectProvider<ChatModel> chatModelProvider,
            ObjectProvider<EmbeddingModel> embeddingModelProvider,
            ObjectProvider<VectorStore> vectorStoreProvider,
            ObjectProvider<ShortUrlService> shortUrlServiceProvider,
            SessionService sessionService,
            ShortUrlRepository repository,
            ShortUrlMapper mapper,
            WebPageScraperService scraper,
            Environment environment,
            Retry aiRetry,
            CircuitBreaker aiCircuitBreaker,
            MeterRegistry meterRegistry,
            @Value("${app.ai.rag.similarity-threshold:0.35}") double similarityThreshold) {
        this.chatModelProvider = chatModelProvider;
        this.embeddingModelProvider = embeddingModelProvider;
        this.vectorStoreProvider = vectorStoreProvider;
        this.shortUrlServiceProvider = shortUrlServiceProvider;
        this.sessionService = sessionService;
        this.repository = repository;
        this.mapper = mapper;
        this.scraper = scraper;
        this.environment = environment;
        this.aiRetry = aiRetry;
        this.aiCircuitBreaker = aiCircuitBreaker;
        this.meterRegistry = meterRegistry;
        this.similarityThreshold = similarityThreshold;
    }

    private record StructuredLinkAnalysis(
            String title,
            String summary,
            String category,
            List<String> tags,
            List<String> suggestedSlugs,
            String safetyStatus,
            String safetyReason
    ) {
    }

    public AiStatusResponse getStatus() {
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        EmbeddingModel embeddingModel = embeddingModelProvider.getIfAvailable();
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();

        String chatProvider = environment.getProperty("AI_PROVIDER",
                environment.getProperty("spring.ai.model.chat", "groq"));
        String embeddingProvider = environment.getProperty("AI_EMBEDDING_PROVIDER",
                environment.getProperty("spring.ai.model.embedding.text", "none"));
        String chatModelName = resolveModelName("GROQ_MODEL", chatProvider, true);
        String embeddingModelName = resolveModelName("AI_EMBEDDING_MODEL", embeddingProvider, false);

        boolean aiEnabled = chatModel != null;
        boolean vectorReady = vectorStore != null && embeddingModel != null;
        String disabledReason = environment.getProperty("app.ai.disabled-reason", "");

        String message;
        if (aiEnabled && vectorReady) {
            message = "AI & RAG Vector Search ready (" + chatProvider + " / " + chatModelName + " + "
                    + embeddingProvider + ").";
        } else if (aiEnabled) {
            message = "Chat AI ready (" + chatProvider + " / " + chatModelName + ").";
        } else if (!disabledReason.isBlank()) {
            message = disabledReason;
        } else {
            message = "AI is disabled. Configure GROQ_API_KEY in .env.";
        }

        return new AiStatusResponse(
                aiEnabled,
                vectorReady,
                chatProvider,
                embeddingProvider,
                chatModelName,
                embeddingModelName,
                message
        );
    }

    /**
     * Scrapes the URL and uses resilient LLM structured output for summary, tags, slugs, and safety status.
     */
    public LinkAnalysisResponse analyzeUrl(String rawUrl) {
        String normalizedUrl = UrlValidator.normalizeAndValidate(rawUrl);
        ChatModel chatModel = requireChatModel();
        ScrapedPage page = scraper.scrapeSafely(normalizedUrl);
        String promptText = buildPageContextPrompt(normalizedUrl, page);

        StructuredLinkAnalysis structured = executeResilient(() -> ChatClient.create(chatModel)
                .prompt()
                .system("""
                        You analyze web URLs for a smart URL shortener.
                        Return concise, accurate metadata:
                        - title: short readable page title (max 80 chars)
                        - summary: 1-2 sentence objective summary (max 240 chars)
                        - category: single category like Docs, Engineering, News, Video, Shopping, Social, Tool, Other
                        - tags: 2 to 4 lowercase keyword tags
                        - suggestedSlugs: 3 URL-safe lowercase kebab-case slugs (3-24 chars, only a-z, 0-9, -)
                        - safetyStatus: SAFE, CAUTION, or UNKNOWN
                        - safetyReason: brief 1-sentence justification
                        """)
                .user(promptText)
                .call()
                .entity(StructuredLinkAnalysis.class));

        if (structured == null) {
            throw new AiUnavailableException("AI model returned an empty analysis response.");
        }

        List<String> cleanSlugs = sanitizeSlugs(structured.suggestedSlugs());
        List<String> cleanTags = structured.tags() == null
                ? List.of()
                : structured.tags().stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .limit(5)
                        .toList();

        return new LinkAnalysisResponse(
                normalizedUrl,
                nonBlankOrFallback(structured.title(), page.title(), normalizedUrl),
                nonBlankOrFallback(structured.summary(), page.description(), "No summary available."),
                nonBlankOrFallback(structured.category(), "General", "General"),
                cleanTags,
                cleanSlugs,
                normalizeSafetyStatus(structured.safetyStatus()),
                nonBlankOrFallback(structured.safetyReason(), "Standard HTTP/HTTPS URL analysis.", "")
        );
    }

    @Transactional
    public void enrichAndIndexById(Long shortUrlId, String requestBaseUrl) {
        repository.findById(shortUrlId)
                .ifPresent(entity -> enrichAndIndex(entity, requestBaseUrl));
    }

    /**
     * Runs non-blocking AI enrichment and pgvector indexing for a saved ShortUrl.
     */
    public void enrichAndIndex(ShortUrl entity, String requestBaseUrl) {
        ScrapedPage page = scraper.scrapeSafely(entity.getOriginalUrl());
        String title = page.title().isBlank() ? entity.getOriginalUrl() : page.title();
        String summary = page.description();
        String category = null;
        String tags = null;
        String safetyStatus = "UNKNOWN";

        ChatModel chatModel = chatModelProvider.getIfAvailable();
        boolean enrichedByAi = false;
        if (chatModel != null) {
            try {
                StructuredLinkAnalysis analysis = executeResilient(() -> ChatClient.create(chatModel)
                        .prompt()
                        .system("""
                                Summarize and classify this link concisely.
                                Keep summary under 220 chars, category to 1 word, tags to 2-4 keywords,
                                and safetyStatus as SAFE, CAUTION, or UNKNOWN.
                                """)
                        .user(buildPageContextPrompt(entity.getOriginalUrl(), page))
                        .call()
                        .entity(StructuredLinkAnalysis.class));

                if (analysis != null) {
                    title = nonBlankOrFallback(analysis.title(), title, entity.getOriginalUrl());
                    summary = nonBlankOrFallback(analysis.summary(), summary, "");
                    category = nonBlankOrFallback(analysis.category(), "General", "General");
                    tags = ShortUrlMapper.joinTags(analysis.tags());
                    safetyStatus = normalizeSafetyStatus(analysis.safetyStatus());
                    enrichedByAi = true;
                }
            } catch (Exception ex) {
                log.warn("AI enrichment skipped for {}: {}", entity.getShortCode(), ex.getMessage());
            }
        }

        meterRegistry.counter("urlshorter.ai.enrichments",
                "outcome", enrichedByAi ? "success" : "skipped").increment();
        boolean indexed = indexInVectorStore(entity, requestBaseUrl, title, summary, category, page);
        entity.applyMetadata(title, summary, category, tags, safetyStatus, indexed);
        log.info("Enriched shortCode={} category={} safetyStatus={} ragIndexed={}",
                entity.getShortCode(), category, safetyStatus, indexed);
    }

    /**
     * Owner-scoped semantic search and grounded RAG Q&A over saved links in pgvector.
     */
    public RagAskResponse askOverLinks(AppUser owner, String question, Integer requestedTopK, String requestBaseUrl) {
        ChatModel chatModel = requireChatModel();
        int topK = requestedTopK == null ? DEFAULT_TOP_K : Math.clamp(requestedTopK, 1, 10);

        List<ShortUrl> matchedEntities = findRelevantLinks(owner.getId(), question, topK);
        if (matchedEntities.isEmpty()) {
            return new RagAskResponse(
                    "I couldn't find any matching saved links yet. Shorten a few URLs first so they can be indexed.",
                    List.of()
            );
        }

        List<ShortUrlResponse> sources = matchedEntities.stream()
                .map(entity -> mapper.toResponse(entity, requestBaseUrl))
                .toList();

        StringBuilder context = new StringBuilder();
        for (int i = 0; i < sources.size(); i++) {
            ShortUrlResponse item = sources.get(i);
            context.append("[%d] Short URL: %s | Original URL: %s | Title: %s | Category: %s | Summary: %s | Clicks: %d%n"
                    .formatted(
                            i + 1,
                            item.shortUrl(),
                            item.originalUrl(),
                            nullSafe(item.title()),
                            nullSafe(item.category()),
                            nullSafe(item.summary()),
                            item.clickCount()
                    ));
        }

        ChatResponse response = executeResilient(() -> ChatClient.create(chatModel)
                .prompt()
                .system("""
                        You are a helpful RAG assistant for a URL shortener knowledge base.
                        Answer the user's question strictly using ONLY the retrieved saved links below.
                        Cite the matching short URLs in your answer. Do not invent links or facts.
                        """)
                .user("Saved Links Context:\n" + context + "\nUser Question: " + question)
                .call()
                .chatResponse());

        logTokenUsage("rag-ask", response);
        return new RagAskResponse(extractText(response), sources);
    }

    /**
     * Multi-turn conversational AI assistant using Spring AI SessionMemoryAdvisor (JDBC) and @Tool calling.
     */
    public AiChatResponse chatWithTools(
            AppUser owner,
            String userMessage,
            String conversationId,
            String requestBaseUrl) {
        ChatModel chatModel = requireChatModel();
        ShortUrlService shortUrlService = shortUrlServiceProvider.getObject();
        String rawSession = (conversationId == null || conversationId.isBlank()) ? "default" : conversationId.trim();
        String scopedSessionId = owner.getId() + ":" + rawSession;

        LinkAssistantTools tools = new LinkAssistantTools(
                owner,
                requestBaseUrl,
                shortUrlService,
                this,
                repository,
                mapper
        );

        ChatResponse response = executeResilient(() -> ChatClient.create(chatModel)
                .prompt()
                .system("""
                        You are an AI assistant inside a URL Shortener app.
                        Use your tools whenever the user wants to shorten a URL, search saved links,
                        view top clicked links, or inspect a short code's details.
                        Always include the resulting short URL clearly in your reply.
                        """)
                .user(userMessage)
                .advisors(SessionMemoryAdvisor.builder(sessionService).build())
                .advisors(spec -> spec.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, scopedSessionId))
                .tools(tools)
                .call()
                .chatResponse());

        logTokenUsage("tool-chat", response);
        return new AiChatResponse(extractText(response), tools.getRelatedLinks());
    }

    public List<ShortUrl> findRelevantLinks(Long ownerId, String query, int topK) {
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore != null) {
            try {
                SearchRequest.Builder searchBuilder = SearchRequest.builder()
                        .query(query)
                        .topK(topK)
                        .similarityThreshold(similarityThreshold);
                if (ownerId != null) {
                    searchBuilder.filterExpression(new FilterExpressionBuilder().eq("ownerId", ownerId).build());
                }

                List<Document> docs = vectorStore.similaritySearch(searchBuilder.build());
                if (docs != null && !docs.isEmpty()) {
                    List<String> orderedCodes = docs.stream()
                            .map(doc -> doc.getMetadata().get("shortCode"))
                            .filter(Objects::nonNull)
                            .map(Object::toString)
                            .distinct()
                            .toList();

                    if (!orderedCodes.isEmpty()) {
                        Map<String, ShortUrl> byCode = new LinkedHashMap<>();
                        for (ShortUrl item : repository.findByOwnerIdAndShortCodeIn(ownerId, orderedCodes)) {
                            byCode.put(item.getShortCode(), item);
                        }
                        List<ShortUrl> ordered = new ArrayList<>();
                        for (String code : orderedCodes) {
                            ShortUrl found = byCode.get(code);
                            if (found != null) {
                                ordered.add(found);
                            }
                        }
                        if (!ordered.isEmpty()) {
                            return ordered;
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Vector search failed, falling back to keyword search: {}", ex.getMessage());
            }
        }

        List<ShortUrl> keywordMatches = repository.searchByOwnerAndKeyword(ownerId, query);
        if (!keywordMatches.isEmpty()) {
            return keywordMatches.stream().limit(topK).toList();
        }
        return List.of();
    }

    public void removeFromVectorStore(String shortCode) {
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null) {
            return;
        }
        try {
            vectorStore.delete(new FilterExpressionBuilder().eq("shortCode", shortCode).build());
        } catch (Exception ex) {
            log.warn("Failed to remove vector entries for {}: {}", shortCode, ex.getMessage());
        }
    }

    private boolean indexInVectorStore(
            ShortUrl entity,
            String requestBaseUrl,
            String title,
            String summary,
            String category,
            ScrapedPage page) {
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null || embeddingModelProvider.getIfAvailable() == null) {
            return false;
        }

        try {
            String shortUrl = mapper.resolveBaseUrl(requestBaseUrl) + "/" + entity.getShortCode();
            String combinedText = """
                    Title: %s
                    Short URL: %s
                    Original URL: %s
                    Category: %s
                    Summary: %s
                    Page Description: %s
                    Content: %s
                    """.formatted(
                    nullSafe(title),
                    shortUrl,
                    entity.getOriginalUrl(),
                    nullSafe(category),
                    nullSafe(summary),
                    page.description(),
                    page.content()
            );

            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("shortCode", entity.getShortCode());
            metadata.put("shortUrl", shortUrl);
            metadata.put("originalUrl", entity.getOriginalUrl());
            metadata.put("title", nullSafe(title));
            metadata.put("category", nullSafe(category));
            if (entity.getOwner() != null && entity.getOwner().getId() != null) {
                metadata.put("ownerId", entity.getOwner().getId());
            }

            List<Document> chunks = TokenTextSplitter.builder().build()
                    .apply(List.of(new Document(combinedText, metadata)));
            vectorStore.add(chunks);
            return true;
        } catch (Exception ex) {
            log.warn("Vector indexing failed for {}: {}", entity.getShortCode(), ex.getMessage());
            return false;
        }
    }

    private <T> T executeResilient(Supplier<T> supplier) {
        Supplier<T> retried = Retry.decorateSupplier(aiRetry, supplier);
        return CircuitBreaker.decorateSupplier(aiCircuitBreaker, retried).get();
    }

    private String extractText(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private void logTokenUsage(String operation, ChatResponse response) {
        if (response == null || response.getMetadata() == null || response.getMetadata().getUsage() == null) {
            return;
        }
        Usage usage = response.getMetadata().getUsage();
        if (usage.getTotalTokens() != null && usage.getTotalTokens() > 0) {
            log.info("AI [{}] tokens -> prompt={}, completion={}, total={}",
                    operation, usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens());
        }
    }

    private ChatModel requireChatModel() {
        ChatModel model = chatModelProvider.getIfAvailable();
        if (model == null) {
            String reason = environment.getProperty("app.ai.disabled-reason",
                    "AI provider is not configured. Add AI_API_KEY in .env and restart the backend.");
            throw new AiUnavailableException(reason);
        }
        return model;
    }

    private String buildPageContextPrompt(String url, ScrapedPage page) {
        return """
                URL: %s
                Page Title: %s
                Meta Description: %s
                Extracted Content: %s
                """.formatted(
                url,
                page.title().isBlank() ? "(unavailable)" : page.title(),
                page.description().isBlank() ? "(unavailable)" : page.description(),
                page.content().isBlank() ? "(could not scrape body; infer cautiously from URL path)" : page.content()
        );
    }

    private List<String> sanitizeSlugs(List<String> rawSlugs) {
        if (rawSlugs == null) {
            return List.of();
        }
        return rawSlugs.stream()
                .filter(Objects::nonNull)
                .map(s -> s.toLowerCase().replaceAll("[^a-z0-9-]+", "-").replaceAll("^-+|-+$", ""))
                .filter(s -> s.length() >= 3 && s.length() <= 32)
                .distinct()
                .limit(3)
                .toList();
    }

    private String normalizeSafetyStatus(String status) {
        if (status == null) {
            return "UNKNOWN";
        }
        String upper = status.trim().toUpperCase();
        if (upper.equals("SAFE") || upper.equals("CAUTION") || upper.equals("UNKNOWN")) {
            return upper;
        }
        return "UNKNOWN";
    }

    private String nonBlankOrFallback(String primary, String secondary, String defaultValue) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        if (secondary != null && !secondary.isBlank()) {
            return secondary.trim();
        }
        return defaultValue;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String resolveModelName(String envKey, String provider, boolean isChat) {
        String explicit = environment.getProperty(envKey);
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        String genericChat = environment.getProperty("AI_CHAT_MODEL");
        if (isChat && genericChat != null && !genericChat.isBlank()) {
            return genericChat.trim();
        }
        if (isChat) {
            return switch (provider.toLowerCase()) {
                case "groq" -> "openai/gpt-oss-120b";
                case "openai" -> "gpt-4o-mini";
                case "ollama" -> "llama3.2";
                default -> "gemini-2.5-flash";
            };
        }
        return switch (provider.toLowerCase()) {
            case "openai" -> "text-embedding-3-small";
            case "ollama" -> "nomic-embed-text";
            case "local" -> "tynko-local-384";
            case "none" -> "none";
            default -> "text-embedding-004";
        };
    }
}
