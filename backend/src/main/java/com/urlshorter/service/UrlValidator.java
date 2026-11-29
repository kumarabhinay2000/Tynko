package com.urlshorter.service;

import com.urlshorter.exception.InvalidUrlException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

public final class UrlValidator {

    private UrlValidator() {
    }

    /**
     * Trims and validates that the input is a well-formed http/https URL with a host.
     */
    public static String normalizeAndValidate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new InvalidUrlException("Please enter a URL to shorten.");
        }

        String trimmed = rawUrl.trim();
        URI parsed;
        try {
            parsed = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new InvalidUrlException("Invalid URL format. Example: https://example.com");
        }

        String scheme = parsed.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new InvalidUrlException("URL must start with http:// or https://");
        }

        String host = parsed.getHost();
        if (host == null || host.isBlank()) {
            throw new InvalidUrlException("URL must include a valid domain host.");
        }

        return parsed.toString();
    }

    /**
     * Checks whether a host resolves only to public addresses before outbound HTML fetching.
     */
    public static boolean isPublicFetchTarget(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null || host.equalsIgnoreCase("localhost")) {
                return false;
            }
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress address : addresses) {
                if (address.isAnyLocalAddress()
                        || address.isLoopbackAddress()
                        || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress()
                        || address.isMulticastAddress()) {
                    return false;
                }
            }
            return true;
        } catch (UnknownHostException | IllegalArgumentException ex) {
            return false;
        }
    }
}
