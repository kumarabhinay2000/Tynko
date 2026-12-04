package com.urlshorter.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Self-contained 384-dimension semantic hashing EmbeddingModel combining normalized tokens,
 * word bigrams, and character trigrams so RAG works reliably without external embedding APIs.
 */
@Service
@ConditionalOnProperty(name = "app.ai.local-vector.enabled", havingValue = "true")
public class LocalSemanticEmbeddingModel implements EmbeddingModel {

    public static final int DIMENSIONS = 384;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from",
            "has", "he", "in", "is", "it", "its", "of", "on", "that", "the",
            "to", "was", "were", "will", "with", "http", "https", "www", "com"
    );

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request.getInstructions();
        List<Embedding> results = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            results.add(new Embedding(embed(inputs.get(i)), i));
        }
        return new EmbeddingResponse(results);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document == null ? "" : getEmbeddingContent(document));
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }

        String normalized = text.toLowerCase(Locale.ROOT);
        String[] rawTokens = normalized.split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();

        for (String token : rawTokens) {
            if (token.length() < 2 || STOP_WORDS.contains(token)) {
                continue;
            }
            tokens.add(token);
            addFeature(vector, "tok:" + token, 1.6f);

            String stem = lightStem(token);
            if (!stem.equals(token)) {
                addFeature(vector, "stm:" + stem, 1.2f);
            }

            if (token.length() >= 3) {
                String padded = "#" + token + "#";
                for (int i = 0; i <= padded.length() - 3; i++) {
                    addFeature(vector, "tri:" + padded.substring(i, i + 3), 0.55f);
                }
            }
        }

        for (int i = 0; i < tokens.size() - 1; i++) {
            addFeature(vector, "bi:" + tokens.get(i) + "_" + tokens.get(i + 1), 1.3f);
        }

        normalizeL2(vector);
        return vector;
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    public static double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0.0d;
        }
        double dot = 0.0d;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
        }
        return Math.max(-1.0d, Math.min(1.0d, dot));
    }

    private void addFeature(float[] vector, String feature, float weight) {
        long hash = fnv1a64(feature);
        int bucket = (int) Long.remainderUnsigned(hash, DIMENSIONS);
        float sign = ((hash >>> 63) == 0) ? 1.0f : -1.0f;
        vector[bucket] += sign * weight;
    }

    private String lightStem(String token) {
        if (token.length() > 5 && token.endsWith("ing")) {
            return token.substring(0, token.length() - 3);
        }
        if (token.length() > 4 && token.endsWith("es")) {
            return token.substring(0, token.length() - 2);
        }
        if (token.length() > 4 && token.endsWith("ed")) {
            return token.substring(0, token.length() - 2);
        }
        if (token.length() > 3 && token.endsWith("s")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }

    private long fnv1a64(String text) {
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < text.length(); i++) {
            hash ^= text.charAt(i);
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private void normalizeL2(float[] vector) {
        double sumSquares = 0.0d;
        for (float v : vector) {
            sumSquares += (double) v * v;
        }
        if (sumSquares <= 1e-12d) {
            return;
        }
        float invNorm = (float) (1.0d / Math.sqrt(sumSquares));
        for (int i = 0; i < vector.length; i++) {
            vector[i] *= invNorm;
        }
    }
}
