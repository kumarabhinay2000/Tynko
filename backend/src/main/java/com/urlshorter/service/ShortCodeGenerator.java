package com.urlshorter.service;

import java.security.SecureRandom;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ShortCodeGenerator {

    private static final String BASE62_ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 7;
    private static final Set<String> RESERVED_CODES = Set.of(
            "api", "error", "health", "actuator", "swagger-ui",
            "login", "register", "logout", "metrics", "prometheus",
            "favicon", "robots", "sitemap", "admin", "status"
    );

    private final SecureRandom random = new SecureRandom();

    /**
     * Generates a random 7-character Base62 code, skipping reserved path segments.
     */
    public String generate() {
        String code;
        do {
            StringBuilder builder = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                int index = random.nextInt(BASE62_ALPHABET.length());
                builder.append(BASE62_ALPHABET.charAt(index));
            }
            code = builder.toString();
        } while (isReserved(code));
        return code;
    }

    public boolean isReserved(String code) {
        return code != null && RESERVED_CODES.contains(code.toLowerCase());
    }
}
