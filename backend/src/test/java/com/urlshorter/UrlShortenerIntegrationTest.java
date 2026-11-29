package com.urlshorter;

import com.urlshorter.config.RequestIdFilter;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.AppUserRepository;
import com.urlshorter.repository.AuditLogRepository;
import com.urlshorter.repository.RevokedTokenRepository;
import com.urlshorter.repository.ShortUrlRepository;
import com.urlshorter.service.RedirectCacheService;
import com.urlshorter.service.ShortUrlService;
import com.urlshorter.service.WebPageScraperService;
import com.urlshorter.service.WebPageScraperService.ScrapedPage;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class UrlShortenerIntegrationTest {

    private static final Pattern SHORT_CODE_PATTERN = Pattern.compile("\"shortCode\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ShortUrlRepository repository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private RedirectCacheService redirectCacheService;

    @Autowired
    private ShortUrlService shortUrlService;

    @Autowired
    private RequestIdFilter requestIdFilter;

    @MockitoBean
    private WebPageScraperService scraperService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(requestIdFilter)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        repository.findAll().forEach(item -> redirectCacheService.evict(item.getShortCode()));
        auditLogRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        repository.deleteAll();
        userRepository.deleteAll();
        when(scraperService.scrapeSafely(anyString()))
                .thenAnswer(inv -> new ScrapedPage(inv.getArgument(0), "Spring Boot Docs", "Official guide", "", true));
    }

    private String registerAndGetToken(String username, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(username, email)))
                .andExpect(status().isCreated())
                .andReturn();

        Matcher matcher = TOKEN_PATTERN.matcher(result.getResponse().getContentAsString());
        if (!matcher.find()) {
            throw new AssertionError("Missing token in auth response");
        }
        return matcher.group(1);
    }

    @Test
    void requireAuthenticationForProtectedEndpointsAndAllowPublicEndpoints() throws Exception {
        mockMvc.perform(get("/api/urls"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", is("nosniff")))
                .andExpect(header().string("X-Frame-Options", is("DENY")))
                .andExpect(jsonPath("$.status", is("UP")));

        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("resilience4j_circuitbreaker")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", is("AI URL Shortener API")));
    }

    @Test
    void shortenRedirectTrackClicksAndDeleteWithOwnership() throws Exception {
        String aliceToken = registerAndGetToken("alice", "alice@example.com");
        String bobToken = registerAndGetToken("bob", "bob@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://spring.io/projects/spring-boot"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.shortCode", notNullValue()))
                .andExpect(jsonPath("$.title", is("Spring Boot Docs")))
                .andReturn();

        Matcher matcher = SHORT_CODE_PATTERN.matcher(createResult.getResponse().getContentAsString());
        if (!matcher.find()) {
            throw new AssertionError("Expected shortCode in response");
        }
        String shortCode = matcher.group(1);

        // Public redirect must work without JWT token and disable HTTP caching for accurate click tracking.
        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isFound())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Location", "https://spring.io/projects/spring-boot"));

        mockMvc.perform(get("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount", is(1)));

        // Bob cannot inspect, update, or delete Alice's link.
        mockMvc.perform(get("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://evil.example.com"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Alice can filter by keyword, update destination/expiry, and verify cache invalidation on redirect.
        mockMvc.perform(get("/api/urls?query=spring")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].shortUrl", endsWith("/" + shortCode)));

        mockMvc.perform(get("/api/urls?query=nonexistent")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(patch("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://docs.spring.io/spring-framework/reference",
                                  "clearExpiration": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalUrl", is("https://docs.spring.io/spring-framework/reference")));

        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://docs.spring.io/spring-framework/reference"));

        mockMvc.perform(delete("/api/urls/" + shortCode)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/audit")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventType", is("URL_DELETE")))
                .andExpect(jsonPath("$.totalElements", is(4)));

        mockMvc.perform(get("/api/audit?eventType=URL_UPDATE")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].eventType", is("URL_UPDATE")));

        mockMvc.perform(get("/api/audit")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventType", is("URL_ACCESS_DENIED")));

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("urlshorter_links_shortened_total")))
                .andExpect(content().string(containsString("urlshorter_redirects_total")))
                .andExpect(content().string(containsString("urlshorter_ai_enrichments_total")))
                .andExpect(content().string(containsString("urlshorter_audit_events_total")));
    }

    @Test
    void loginCustomSlugConflictAndValidationErrors() throws Exception {
        String token = registerAndGetToken("carol", "carol@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usernameOrEmail": "carol@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.user.username", is("carol")));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("carol@example.com")));

        String payload = """
                {
                  "originalUrl": "https://react.dev",
                  "customSlug": "react-docs"
                }
                """;

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode", is("react-docs")));

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("react-docs")));

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Malformed")));

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://example.com/blocked-slug",
                                  "customSlug": "swagger-ui"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "carol",
                                  "email": "carol2@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usernameOrEmail": "carol",
                                  "password": "WrongPassword!"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        assertThat(auditLogRepository.findAll())
                .anySatisfy(entry -> {
                    assertThat(entry.getEventType()).isEqualTo("AUTH_LOGIN");
                    assertThat(entry.getOutcome()).isEqualTo("FAILURE");
                    assertThat(entry.getActorUsername()).isEqualTo("carol");
                });

        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.message", containsString("not supported")));

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        assertThat(auditLogRepository.findAll())
                .anySatisfy(entry -> {
                    assertThat(entry.getEventType()).isEqualTo("AUTH_LOGOUT");
                    assertThat(entry.getOutcome()).isEqualTo("SUCCESS");
                    assertThat(entry.getActorUsername()).isEqualTo("carol");
                });
    }

    @Test
    void expiredLinkReturnsGoneAndScheduledPurgeCleansIt() throws Exception {
        registerAndGetToken("dave", "dave@example.com");
        AppUser owner = userRepository.findByUsernameIgnoreCase("dave").orElseThrow();
        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        repository.save(new ShortUrl("expired1", "https://example.com/old", past, owner));

        mockMvc.perform(get("/expired1"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message", containsString("expired")));

        int removed = shortUrlService.purgeExpiredLinks();
        assertThat(removed).isEqualTo(1);
        assertThat(repository.findByShortCode("expired1")).isEmpty();
    }

    @Test
    void reportAiStatusAndReturnServiceUnavailableWhenAiDisabled() throws Exception {
        String token = registerAndGetToken("eve", "eve@example.com");

        mockMvc.perform(get("/api/ai/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiEnabled", is(false)))
                .andExpect(jsonPath("$.vectorStoreAvailable", is(false)));

        mockMvc.perform(get("/api/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxUrlLength", is(2048)))
                .andExpect(jsonPath("$.slugMinLength", is(3)))
                .andExpect(jsonPath("$.slugMaxLength", is(32)));

        mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "Find my spring links" }
                                """))
                .andExpect(status().isServiceUnavailable());
    }
}
