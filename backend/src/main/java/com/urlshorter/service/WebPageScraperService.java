package com.urlshorter.service;

import java.io.IOException;
import java.net.URI;
import org.jsoup.Connection.Response;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class WebPageScraperService {

    private static final Logger log = LoggerFactory.getLogger(WebPageScraperService.class);
    private static final int TIMEOUT_MS = 5000;
    private static final int MAX_BODY_BYTES = 512 * 1024;
    private static final int MAX_TEXT_CHARS = 6000;
    private static final int MAX_REDIRECT_HOPS = 3;

    public record ScrapedPage(String url, String title, String description, String content, boolean fetched) {
    }

    /**
     * Safely fetches public webpage metadata and text; re-validates every redirect hop against SSRF.
     */
    public ScrapedPage scrapeSafely(String url) {
        try {
            String currentUrl = url;
            for (int hop = 0; hop <= MAX_REDIRECT_HOPS; hop++) {
                if (!UrlValidator.isPublicFetchTarget(currentUrl)) {
                    log.debug("Blocked non-public scrape target: {}", currentUrl);
                    return new ScrapedPage(url, "", "", "", false);
                }

                Response response = Jsoup.connect(currentUrl)
                        .userAgent("Mozilla/5.0 (compatible; UrlShorterBot/1.0)")
                        .timeout(TIMEOUT_MS)
                        .maxBodySize(MAX_BODY_BYTES)
                        .followRedirects(false)
                        .execute();

                int status = response.statusCode();
                if (status >= 300 && status < 400) {
                    String location = response.header("Location");
                    if (location == null || location.isBlank() || hop == MAX_REDIRECT_HOPS) {
                        return new ScrapedPage(url, "", "", "", false);
                    }
                    URI resolved = URI.create(currentUrl).resolve(location.trim());
                    currentUrl = UrlValidator.normalizeAndValidate(resolved.toString());
                    continue;
                }

                Document doc = response.parse();
                String title = safeTrim(doc.title(), 300);
                String description = safeTrim(doc.select("meta[name=description]").attr("content"), 500);
                String bodyText = doc.body() != null ? doc.body().text() : "";
                String truncatedBody = safeTrim(bodyText, MAX_TEXT_CHARS);

                return new ScrapedPage(url, title, description, truncatedBody, true);
            }
            return new ScrapedPage(url, "", "", "", false);
        } catch (RuntimeException | IOException ex) {
            log.debug("Could not scrape {}: {}", url, ex.getMessage());
            return new ScrapedPage(url, "", "", "", false);
        }
    }

    private String safeTrim(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        String normalized = value.replaceAll("\\s+", " ").trim();
        return normalized.length() > maxLen ? normalized.substring(0, maxLen) : normalized;
    }
}
