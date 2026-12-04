package com.urlshorter.service;

import com.urlshorter.model.ShortUrlVectorEntry;
import com.urlshorter.repository.ShortUrlVectorRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Persistent JPA/PostgreSQL-backed Spring AI VectorStore using LocalSemanticEmbeddingModel,
 * requiring no external vector DB extension while keeping full SearchRequest and Filter compatibility.
 */
@Service
@ConditionalOnProperty(name = "app.ai.local-vector.enabled", havingValue = "true")
public class JpaSemanticVectorStore implements VectorStore {

    private final ShortUrlVectorRepository vectorRepository;
    private final EmbeddingModel embeddingModel;
    private final ObjectMapper objectMapper;

    public JpaSemanticVectorStore(
            ShortUrlVectorRepository vectorRepository,
            EmbeddingModel embeddingModel,
            ObjectMapper objectMapper) {
        this.vectorRepository = vectorRepository;
        this.embeddingModel = embeddingModel;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void add(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return;
        }

        List<ShortUrlVectorEntry> entries = new ArrayList<>(documents.size());
        for (Document doc : documents) {
            Map<String, Object> metadata = doc.getMetadata();
            String docId = doc.getId() != null && !doc.getId().isBlank()
                    ? doc.getId()
                    : UUID.randomUUID().toString();
            String shortCode = asString(metadata.get("shortCode"), "unknown");
            Long ownerId = asLong(metadata.get("ownerId"));
            String content = doc.getText() == null ? "" : doc.getText();
            float[] vector = embeddingModel.embed(doc);

            entries.add(new ShortUrlVectorEntry(
                    docId,
                    shortCode,
                    ownerId,
                    content,
                    serialize(metadata),
                    serialize(vector)));
        }
        vectorRepository.saveAll(entries);
    }

    @Override
    @Transactional
    public void delete(List<String> idList) {
        if (idList != null && !idList.isEmpty()) {
            vectorRepository.deleteByDocIdIn(idList);
        }
    }

    @Override
    @Transactional
    public void delete(Filter.Expression filterExpression) {
        if (filterExpression == null) {
            return;
        }
        String shortCode = extractStringFilter(filterExpression, "shortCode");
        if (shortCode != null) {
            vectorRepository.deleteByShortCode(shortCode);
            return;
        }
        Long ownerId = extractLongFilter(filterExpression, "ownerId");
        if (ownerId != null) {
            vectorRepository.deleteByOwnerId(ownerId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Document> similaritySearch(SearchRequest request) {
        if (request == null || request.getQuery() == null || request.getQuery().isBlank()) {
            return List.of();
        }

        Long ownerFilter = extractLongFilter(request.getFilterExpression(), "ownerId");
        List<ShortUrlVectorEntry> candidates = ownerFilter != null
                ? vectorRepository.findByOwnerId(ownerFilter)
                : vectorRepository.findAll();

        if (candidates.isEmpty()) {
            return List.of();
        }

        float[] queryVector = embeddingModel.embed(request.getQuery());
        double threshold = request.getSimilarityThreshold();
        int topK = Math.max(1, request.getTopK());

        record ScoredDoc(Document doc, double score) {
        }

        List<ScoredDoc> matches = new ArrayList<>();
        for (ShortUrlVectorEntry entry : candidates) {
            float[] candidateVector = deserializeVector(entry.getEmbeddingJson());
            double score = LocalSemanticEmbeddingModel.cosineSimilarity(queryVector, candidateVector);
            if (score >= threshold) {
                Map<String, Object> metadata = deserializeMetadata(entry.getMetadataJson());
                Document doc = Document.builder()
                        .id(entry.getDocId())
                        .text(entry.getContent())
                        .metadata(metadata)
                        .score(score)
                        .build();
                matches.add(new ScoredDoc(doc, score));
            }
        }

        return matches.stream()
                .sorted(Comparator.comparingDouble(ScoredDoc::score).reversed())
                .limit(topK)
                .map(ScoredDoc::doc)
                .toList();
    }

    private String extractStringFilter(Filter.Expression expr, String targetKey) {
        if (expr == null) {
            return null;
        }
        if (expr.type() == Filter.ExpressionType.EQ
                && expr.left() instanceof Filter.Key key
                && targetKey.equals(key.key())
                && expr.right() instanceof Filter.Value val
                && val.value() != null) {
            return String.valueOf(val.value());
        }
        return null;
    }

    private Long extractLongFilter(Filter.Expression expr, String targetKey) {
        String raw = extractStringFilter(expr, targetKey);
        if (raw == null) {
            return null;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private float[] deserializeVector(String json) {
        try {
            return objectMapper.readValue(json, float[].class);
        } catch (Exception ex) {
            return new float[0];
        }
    }

    private Map<String, Object> deserializeMetadata(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String asString(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private Long asLong(Object value) {
        if (value instanceof Number num) {
            return num.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
