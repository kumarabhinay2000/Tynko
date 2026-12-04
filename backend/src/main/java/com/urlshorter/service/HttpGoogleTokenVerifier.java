package com.urlshorter.service;

import com.urlshorter.exception.GoogleAuthException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Verifies Google Identity Services ID tokens against Google's tokeninfo endpoint.
 */
@Service
public class HttpGoogleTokenVerifier implements GoogleTokenVerifier {

    private static final String TOKEN_INFO_ENDPOINT = "https://oauth2.googleapis.com/tokeninfo?id_token=";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public HttpGoogleTokenVerifier(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public GoogleUserInfo verify(String idToken, String expectedClientId) {
        if (idToken == null || idToken.isBlank()) {
            throw new GoogleAuthException(HttpStatus.BAD_REQUEST, "Google ID token is required.");
        }

        try {
            String encodedToken = URLEncoder.encode(idToken.trim(), StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(TOKEN_INFO_ENDPOINT + encodedToken))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new GoogleAuthException(HttpStatus.UNAUTHORIZED, "Google sign-in token could not be verified.");
            }

            Map<String, Object> claims = objectMapper.readValue(
                    response.body(),
                    new TypeReference<Map<String, Object>>() {
                    }
            );

            String audience = asString(claims.get("aud"));
            if (!expectedClientId.equals(audience)) {
                throw new GoogleAuthException(
                        HttpStatus.UNAUTHORIZED,
                        "Google sign-in token audience does not match this app."
                );
            }

            String issuer = asString(claims.get("iss"));
            if (!"https://accounts.google.com".equals(issuer) && !"accounts.google.com".equals(issuer)) {
                throw new GoogleAuthException(HttpStatus.UNAUTHORIZED, "Invalid Google token issuer.");
            }

            long expEpoch = parseLong(claims.get("exp"));
            if (expEpoch <= Instant.now().getEpochSecond()) {
                throw new GoogleAuthException(
                        HttpStatus.UNAUTHORIZED,
                        "Google sign-in session has expired. Please try again."
                );
            }

            String sub = asString(claims.get("sub"));
            String email = asString(claims.get("email"));
            boolean emailVerified = parseBoolean(claims.get("email_verified"));
            String name = asString(claims.get("name"));

            if (sub == null || sub.isBlank() || email == null || email.isBlank()) {
                throw new GoogleAuthException(
                        HttpStatus.UNAUTHORIZED,
                        "Google account response is missing required identity fields."
                );
            }
            if (!emailVerified) {
                throw new GoogleAuthException(
                        HttpStatus.UNAUTHORIZED,
                        "Google email address must be verified before signing in."
                );
            }

            return new GoogleUserInfo(sub, email.trim().toLowerCase(), name, true);
        } catch (GoogleAuthException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new GoogleAuthException(HttpStatus.UNAUTHORIZED, "Google sign-in verification was interrupted.");
        } catch (Exception ex) {
            throw new GoogleAuthException(HttpStatus.UNAUTHORIZED, "Unable to verify Google sign-in token right now.");
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean parseBoolean(Object value) {
        if (value instanceof Boolean boolVal) {
            return boolVal;
        }
        return value != null && "true".equalsIgnoreCase(String.valueOf(value));
    }

    private long parseLong(Object value) {
        if (value instanceof Number numVal) {
            return numVal.longValue();
        }
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
