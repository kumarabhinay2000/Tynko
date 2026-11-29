package com.urlshorter.service;

import com.urlshorter.dto.AiChatResponse;
import com.urlshorter.dto.LinkAnalysisResponse;
import com.urlshorter.dto.RagAskResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import com.urlshorter.service.WebPageScraperService.ScrapedPage;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter.Expression;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiLinkServiceTest {

    @SuppressWarnings("unchecked")
    private <T> ObjectProvider<T> providerOf(T instance) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(instance);
        when(provider.getObject()).thenReturn(instance);
        return provider;
    }

    private SessionService createInMemorySessionService() {
        return DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .build();
    }

    private AppUser fakeUser(Long id) {
        AppUser user = new AppUser("alice", "alice@example.com", "hashed", "USER");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void analyzeUrlReturnsSanitizedSlugsAndMetadata() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        String json = """
                {
                  "title": "Spring AI Reference",
                  "summary": "Official documentation for Spring AI RAG and tool calling.",
                  "category": "Docs",
                  "tags": ["spring", "ai", "java"],
                  "suggestedSlugs": ["Spring AI Docs!", "rag-guide", "x"],
                  "safetyStatus": "SAFE",
                  "safetyReason": "Official Spring documentation site."
                }
                """;
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));

        WebPageScraperService scraper = mock(WebPageScraperService.class);
        when(scraper.scrapeSafely("https://docs.spring.io/spring-ai/reference"))
                .thenReturn(new ScrapedPage(
                        "https://docs.spring.io/spring-ai/reference",
                        "Spring AI",
                        "Docs",
                        "Spring AI reference documentation",
                        true));

        AiLinkService service = new AiLinkService(
                providerOf(chatModel),
                providerOf(null),
                providerOf(null),
                providerOf(null),
                createInMemorySessionService(),
                mock(ShortUrlRepository.class),
                new ShortUrlMapper(""),
                scraper,
                new MockEnvironment(),
                Retry.ofDefaults("testRetry"),
                CircuitBreaker.ofDefaults("testCb"),
                new SimpleMeterRegistry(),
                0.35);

        LinkAnalysisResponse result = service.analyzeUrl("https://docs.spring.io/spring-ai/reference");

        assertThat(result.title()).isEqualTo("Spring AI Reference");
        assertThat(result.category()).isEqualTo("Docs");
        assertThat(result.safetyStatus()).isEqualTo("SAFE");
        assertThat(result.suggestedSlugs()).containsExactly("spring-ai-docs", "rag-guide");
    }

    @Test
    void askOverLinksAndSessionMemoryAndVectorDeleteWork() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(
                        new AssistantMessage("Check http://localhost:8080/spring-ai for Spring AI docs.")))));

        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("Spring AI docs", Map.of("shortCode", "spring-ai"))));

        AppUser owner = fakeUser(42L);
        ShortUrl entity = new ShortUrl("spring-ai", "https://docs.spring.io/spring-ai/reference", null, owner);
        entity.applyMetadata("Spring AI Docs", "RAG and tool calling guide", "Docs", "spring, ai", "SAFE", true);

        ShortUrlRepository repository = mock(ShortUrlRepository.class);
        when(repository.findByOwnerIdAndShortCodeIn(42L, List.of("spring-ai"))).thenReturn(List.of(entity));

        SessionService sessionService = createInMemorySessionService();

        AiLinkService service = new AiLinkService(
                providerOf(chatModel),
                providerOf(mock(EmbeddingModel.class)),
                providerOf(vectorStore),
                providerOf(mock(ShortUrlService.class)),
                sessionService,
                repository,
                new ShortUrlMapper(""),
                mock(WebPageScraperService.class),
                new MockEnvironment(),
                Retry.ofDefaults("testRetry"),
                CircuitBreaker.ofDefaults("testCb"),
                new SimpleMeterRegistry(),
                0.35);

        RagAskResponse response = service.askOverLinks(owner, "Where are my Spring AI docs?", 3, "http://localhost:8080");
        assertThat(response.answer()).contains("http://localhost:8080/spring-ai");
        assertThat(response.sources()).hasSize(1);

        AiChatResponse chatResponse = service.chatWithTools(owner, "Hi", "session-1", "http://localhost:8080");
        assertThat(chatResponse.reply()).isNotBlank();
        assertThat(sessionService.getMessages("42:session-1")).isNotEmpty();

        service.removeFromVectorStore("spring-ai");
        verify(vectorStore).delete(any(Expression.class));
    }

    @Test
    void getStatusReturnsGroqProviderAndModelWhenConfigured() {
        ChatModel chatModel = mock(ChatModel.class);
        MockEnvironment env = new MockEnvironment();
        env.setProperty("AI_PROVIDER", "groq");
        env.setProperty("GROQ_MODEL", "openai/gpt-oss-120b");

        AiLinkService service = new AiLinkService(
                providerOf(chatModel),
                providerOf(null),
                providerOf(null),
                providerOf(null),
                createInMemorySessionService(),
                mock(ShortUrlRepository.class),
                new ShortUrlMapper(""),
                mock(WebPageScraperService.class),
                env,
                Retry.ofDefaults("testRetry"),
                CircuitBreaker.ofDefaults("testCb"),
                new SimpleMeterRegistry(),
                0.35);

        var status = service.getStatus();
        assertThat(status.aiEnabled()).isTrue();
        assertThat(status.vectorStoreAvailable()).isFalse();
        assertThat(status.chatProvider()).isEqualTo("groq");
        assertThat(status.chatModel()).isEqualTo("openai/gpt-oss-120b");
        assertThat(status.message()).contains("Chat AI ready (groq / openai/gpt-oss-120b)");
    }
}
