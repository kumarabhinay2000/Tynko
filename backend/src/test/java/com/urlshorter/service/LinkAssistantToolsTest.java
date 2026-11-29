package com.urlshorter.service;

import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LinkAssistantToolsTest {

    private AppUser userWithId(Long id, String username) {
        AppUser user = new AppUser(username, username + "@example.com", "hashed", "USER");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void invokesOwnerScopedToolsAndEnforcesOwnershipOnDetailsLookup() {
        AppUser alice = userWithId(1L, "alice");
        AppUser bob = userWithId(2L, "bob");
        String baseUrl = "http://localhost:8080";

        ShortUrlService shortUrlService = mock(ShortUrlService.class);
        AiLinkService aiLinkService = mock(AiLinkService.class);
        ShortUrlRepository repository = mock(ShortUrlRepository.class);
        ShortUrlMapper mapper = new ShortUrlMapper("");

        ShortUrlResponse createdDto = new ShortUrlResponse(
                "docs",
                "http://localhost:8080/docs",
                "https://spring.io/guides",
                null,
                null,
                false,
                0L,
                "Spring Guides",
                "Guides overview",
                "Docs",
                List.of("spring"),
                "SAFE",
                true
        );
        when(shortUrlService.createShortUrl(alice, "https://spring.io/guides", "docs", true, null, baseUrl))
                .thenReturn(createdDto);

        ShortUrl aliceLink = new ShortUrl("top1", "https://example.com/top", null, alice);
        aliceLink.applyMetadata("Top Link", "Popular docs", "Docs", "java", "SAFE", true);
        ShortUrl bobLink = new ShortUrl("bob1", "https://example.com/bob", null, bob);

        when(aiLinkService.findRelevantLinks(1L, "spring", 5)).thenReturn(List.of(aliceLink));
        when(repository.findTop10ByOwnerIdOrderByClickCountDescCreatedAtDesc(1L)).thenReturn(List.of(aliceLink));
        when(repository.findByShortCode("top1")).thenReturn(Optional.of(aliceLink));
        when(repository.findByShortCode("bob1")).thenReturn(Optional.of(bobLink));

        LinkAssistantTools tools = new LinkAssistantTools(
                alice, baseUrl, shortUrlService, aiLinkService, repository, mapper);

        assertThat(tools.shortenUrl("https://spring.io/guides", "docs").shortCode()).isEqualTo("docs");
        assertThat(tools.searchSavedLinks("spring")).hasSize(1);
        assertThat(tools.getTopClickedLinks()).hasSize(1);
        assertThat(tools.getLinkDetails("top1").shortCode()).isEqualTo("top1");
        assertThat(tools.getLinkDetails("bob1")).isNull();
        assertThat(tools.getRelatedLinks()).extracting(ShortUrlResponse::shortCode)
                .containsExactly("docs", "top1");
    }
}
