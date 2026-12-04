package com.urlshorter.config;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Activates only the configured AI chat/embedding provider auto-configurations so
 * multi-provider starters can coexist cleanly and missing keys never break startup.
 */
public class AiEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String GUARD_SOURCE = "aiConfigGuard";

    private static final List<String> UNUSED_MODALITY_AUTOCONFIGS = List.of(
            "org.springframework.ai.model.google.genai.autoconfigure.image.GoogleGenAiImageConnectionAutoConfiguration",
            "org.springframework.ai.model.google.genai.autoconfigure.image.GoogleGenAiImageAutoConfiguration",
            "org.springframework.ai.model.google.genai.autoconfigure.tts.GoogleGenAiTextToSpeechConnectionAutoConfiguration",
            "org.springframework.ai.model.google.genai.autoconfigure.tts.GoogleGenAiTextToSpeechAutoConfiguration",
            "org.springframework.ai.model.google.genai.autoconfigure.transcription.GoogleGenAiTranscriptionConnectionAutoConfiguration",
            "org.springframework.ai.model.google.genai.autoconfigure.transcription.GoogleGenAiTranscriptionAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiResponsesChatAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiImageAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiAudioTranscriptionAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiModerationAutoConfiguration",
            "org.springframework.ai.model.openai.autoconfigure.OpenAiDecisionAutoConfiguration",
            "org.springframework.ai.model.ollama.autoconfigure.OllamaDecisionAutoConfiguration"
    );

    private static final String GOOGLE_CHAT =
            "org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatAutoConfiguration";
    private static final String OPENAI_CHAT =
            "org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration";
    private static final String OLLAMA_CHAT =
            "org.springframework.ai.model.ollama.autoconfigure.OllamaChatAutoConfiguration";

    private static final String GOOGLE_EMBEDDING_CONN =
            "org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration";
    private static final String GOOGLE_EMBEDDING =
            "org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiTextEmbeddingAutoConfiguration";
    private static final String OPENAI_EMBEDDING =
            "org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration";
    private static final String OLLAMA_EMBEDDING =
            "org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration";
    private static final String OLLAMA_API =
            "org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration";
    private static final String PGVECTOR_AUTO_CONFIG =
            "org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String chatProvider = environment.getProperty("spring.ai.model.chat", "groq").trim();
        String embeddingProvider = environment.getProperty("spring.ai.model.embedding.text", "none").trim();
        String apiKey = environment.getProperty("AI_API_KEY", "").trim();
        if (apiKey.isEmpty()) {
            apiKey = environment.getProperty("GROQ_API_KEY",
                    environment.getProperty("OPENAI_API_KEY", "")).trim();
        }
        if (apiKey.isEmpty()) {
            apiKey = resolveKeyFromDotEnv();
        }

        Map<String, Object> overrides = new LinkedHashMap<>();
        if (!apiKey.isEmpty()) {
            overrides.put("GROQ_API_KEY", apiKey);
            overrides.put("AI_API_KEY", apiKey);
            overrides.put("spring.ai.openai.api-key", apiKey);
        }
        List<String> excludes = new ArrayList<>();

        String existingExcludes = environment.getProperty("spring.autoconfigure.exclude", "");
        if (!existingExcludes.isBlank()) {
            excludes.add(existingExcludes);
        }

        excludes.addAll(UNUSED_MODALITY_AUTOCONFIGS);

        if (requiresApiKey(chatProvider) && apiKey.isEmpty()) {
            chatProvider = "none";
            overrides.put("spring.ai.model.chat", "none");
            overrides.put("app.ai.disabled-reason",
                    "AI API key is empty. Add GROQ_API_KEY or AI_API_KEY in .env to enable AI features.");
        } else if ("groq".equalsIgnoreCase(chatProvider)) {
            overrides.put("spring.ai.model.chat", "openai");
        }

        if (requiresApiKey(embeddingProvider) && apiKey.isEmpty()) {
            embeddingProvider = "none";
            overrides.put("spring.ai.model.embedding.text", "none");
        }

        boolean isGoogleChat = "google-genai".equalsIgnoreCase(chatProvider);
        boolean isOpenAiChat = "openai".equalsIgnoreCase(chatProvider) || "groq".equalsIgnoreCase(chatProvider);
        boolean isOllamaChat = "ollama".equalsIgnoreCase(chatProvider);

        if (!isGoogleChat) {
            excludes.add(GOOGLE_CHAT);
        }
        if (!isOpenAiChat) {
            excludes.add(OPENAI_CHAT);
        }
        if (!isOllamaChat) {
            excludes.add(OLLAMA_CHAT);
        }

        boolean isGoogleEmbedding = "google-genai".equalsIgnoreCase(embeddingProvider);
        boolean isOpenAiEmbedding = "openai".equalsIgnoreCase(embeddingProvider);
        boolean isOllamaEmbedding = "ollama".equalsIgnoreCase(embeddingProvider);
        boolean isLocalEmbedding = "local".equalsIgnoreCase(embeddingProvider);

        if (isLocalEmbedding) {
            overrides.put("app.ai.local-vector.enabled", "true");
        }

        if (!isGoogleEmbedding) {
            excludes.add(GOOGLE_EMBEDDING_CONN);
            excludes.add(GOOGLE_EMBEDDING);
        }
        if (!isOpenAiEmbedding) {
            excludes.add(OPENAI_EMBEDDING);
        }
        if (!isOllamaEmbedding) {
            excludes.add(OLLAMA_EMBEDDING);
        }
        if (!isOllamaChat && !isOllamaEmbedding) {
            excludes.add(OLLAMA_API);
        }
        if ("none".equalsIgnoreCase(embeddingProvider)
                || isLocalEmbedding
                || (!isGoogleEmbedding && !isOpenAiEmbedding && !isOllamaEmbedding)) {
            excludes.add(PGVECTOR_AUTO_CONFIG);
        }

        overrides.put("spring.autoconfigure.exclude", String.join(",", excludes));
        environment.getPropertySources().addFirst(new MapPropertySource(GUARD_SOURCE, overrides));
    }

    private boolean requiresApiKey(String provider) {
        return "google-genai".equalsIgnoreCase(provider)
                || "openai".equalsIgnoreCase(provider)
                || "groq".equalsIgnoreCase(provider);
    }

    private String resolveKeyFromDotEnv() {
        for (Path path : List.of(Path.of(".env"), Path.of("../.env"))) {
            if (Files.isRegularFile(path)) {
                try (InputStream in = Files.newInputStream(path)) {
                    Properties props = new Properties();
                    props.load(in);
                    String key = props.getProperty("GROQ_API_KEY");
                    if (key == null || key.isBlank()) {
                        key = props.getProperty("AI_API_KEY");
                    }
                    if (key != null && !key.isBlank() && !key.contains("your-groq-api-key")) {
                        return key.trim();
                    }
                } catch (Exception ignored) {
                    // Ignore transient file read issues
                }
            }
        }
        return "";
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
