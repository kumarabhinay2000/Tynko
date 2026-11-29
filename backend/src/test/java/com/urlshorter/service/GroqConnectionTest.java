package com.urlshorter.service;

import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GroqConnectionTest {

    private static final String DEFAULT_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String DEFAULT_MODEL = "openai/gpt-oss-120b";

    @Test
    @DisplayName("Verify live Groq API connection and chat response using configured credentials")
    void testGroqApiConnection() throws Exception {
        String apiKey = resolveApiKey();
        Assumptions.assumeTrue(
                apiKey != null && !apiKey.isBlank() && !apiKey.contains("your-groq-api-key"),
                "Skipping Groq live connection test: GROQ_API_KEY is not configured."
        );

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();

        String payload = """
                {
                  "model": "%s",
                  "messages": [
                    {"role": "user", "content": "Respond with the word 'PONG' only."}
                  ],
                  "temperature": 0.2
                }
                """.formatted(DEFAULT_MODEL);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(DEFAULT_URL))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode())
                .as("Groq API responded with error status: " + response.body())
                .isEqualTo(200);

        assertThat(response.body())
                .as("Groq response body should contain choices")
                .contains("choices")
                .contains(DEFAULT_MODEL);
    }

    private String resolveApiKey() {
        String envKey = System.getenv("GROQ_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        String sysProp = System.getProperty("GROQ_API_KEY");
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim();
        }

        Path envFile = Path.of(".env");
        if (!Files.exists(envFile)) {
            envFile = Path.of("../.env");
        }
        if (Files.exists(envFile)) {
            try (InputStream in = new FileInputStream(envFile.toFile())) {
                Properties props = new Properties();
                props.load(in);
                String val = props.getProperty("GROQ_API_KEY");
                if (val != null && !val.isBlank()) {
                    return val.trim();
                }
            } catch (Exception ignored) {
                // Ignore failure reading local .env
            }
        }
        return null;
    }
}
