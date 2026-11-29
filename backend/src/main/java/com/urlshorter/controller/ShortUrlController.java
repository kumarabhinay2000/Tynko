package com.urlshorter.controller;

import com.urlshorter.dto.PagedUrlResponse;
import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.dto.ShortenRequest;
import com.urlshorter.dto.UpdateShortUrlRequest;
import com.urlshorter.model.AppUser;
import com.urlshorter.service.CurrentUserService;
import com.urlshorter.service.ShortUrlService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/urls")
@SecurityRequirement(name = "bearerAuth")
public class ShortUrlController {

    private final ShortUrlService shortUrlService;
    private final CurrentUserService currentUserService;

    public ShortUrlController(ShortUrlService shortUrlService, CurrentUserService currentUserService) {
        this.shortUrlService = shortUrlService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<ShortUrlResponse> create(@Valid @RequestBody ShortenRequest request) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        ShortUrlResponse response = shortUrlService.createShortUrl(
                owner,
                request.originalUrl(),
                request.customSlug(),
                request.enrichWithAi(),
                request.expiresAt(),
                baseUrl
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public PagedUrlResponse listRecent(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        return shortUrlService.getRecentUrls(owner, page, size, query, baseUrl);
    }

    @GetMapping("/{shortCode}")
    public ShortUrlResponse getDetails(@PathVariable String shortCode) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        return shortUrlService.getUrlDetails(owner, shortCode, baseUrl);
    }

    @PatchMapping("/{shortCode}")
    public ShortUrlResponse update(
            @PathVariable String shortCode,
            @Valid @RequestBody UpdateShortUrlRequest request) {
        AppUser owner = currentUserService.requireCurrentUser();
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        return shortUrlService.updateShortUrl(
                owner,
                shortCode,
                request.originalUrl(),
                request.expiresAt(),
                request.clearExpiration(),
                baseUrl
        );
    }

    @DeleteMapping("/{shortCode}")
    public ResponseEntity<Void> delete(@PathVariable String shortCode) {
        AppUser owner = currentUserService.requireCurrentUser();
        shortUrlService.deleteShortUrl(owner, shortCode);
        return ResponseEntity.noContent().build();
    }
}
