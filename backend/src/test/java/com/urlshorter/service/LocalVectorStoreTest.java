package com.urlshorter.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.urlshorter.model.ShortUrlVectorEntry;
import com.urlshorter.repository.ShortUrlVectorRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import tools.jackson.databind.ObjectMapper;

class LocalVectorStoreTest {

    @Test
    void embeddingModelScoresSemanticallyRelatedTextHigher() {
        LocalSemanticEmbeddingModel model = new LocalSemanticEmbeddingModel();
        assertThat(model.dimensions()).isEqualTo(LocalSemanticEmbeddingModel.DIMENSIONS);

        float[] query = model.embed("spring boot documentation guide");
        float[] related = model.embed("Official Spring Boot Framework Documentation and Starter Guides");
        float[] unrelated = model.embed("Cooking Italian pasta recipes with fresh tomatoes");

        double simRelated = LocalSemanticEmbeddingModel.cosineSimilarity(query, related);
        double simUnrelated = LocalSemanticEmbeddingModel.cosineSimilarity(query, unrelated);

        assertThat(simRelated).isGreaterThan(0.35d);
        assertThat(simRelated).isGreaterThan(simUnrelated);
    }

    @Test
    void jpaSemanticVectorStoreIndexesSearchesByOwnerAndDeletes() {
        ShortUrlVectorRepository repository = mock(ShortUrlVectorRepository.class);
        List<ShortUrlVectorEntry> stored = new ArrayList<>();
        when(repository.saveAll(anyList())).thenAnswer(inv -> {
            List<ShortUrlVectorEntry> items = inv.getArgument(0);
            stored.addAll(items);
            return items;
        });
        when(repository.findByOwnerId(7L)).thenAnswer(inv -> stored.stream()
                .filter(entry -> Long.valueOf(7L).equals(entry.getOwnerId()))
                .toList());

        LocalSemanticEmbeddingModel embeddingModel = new LocalSemanticEmbeddingModel();
        JpaSemanticVectorStore store = new JpaSemanticVectorStore(
                repository, embeddingModel, new ObjectMapper());

        store.add(List.of(
                new Document("React frontend UI library tutorial and hooks documentation",
                        Map.of("shortCode", "react-docs", "ownerId", 7L)),
                new Document("PostgreSQL database backup and flyway migration scripts",
                        Map.of("shortCode", "pg-backup", "ownerId", 7L)),
                new Document("React state management for another owner",
                        Map.of("shortCode", "other-react", "ownerId", 99L))));

        SearchRequest req = SearchRequest.builder()
                .query("react hooks tutorial")
                .topK(2)
                .similarityThreshold(0.20)
                .filterExpression(new FilterExpressionBuilder().eq("ownerId", 7L).build())
                .build();

        List<Document> hits = store.similaritySearch(req);
        assertThat(hits).isNotEmpty();
        assertThat(hits.get(0).getMetadata().get("shortCode")).isEqualTo("react-docs");
        assertThat(hits.stream().map(d -> d.getMetadata().get("shortCode"))).doesNotContain("other-react");

        store.delete(new FilterExpressionBuilder().eq("shortCode", "react-docs").build());
        verify(repository).deleteByShortCode("react-docs");
    }
}
