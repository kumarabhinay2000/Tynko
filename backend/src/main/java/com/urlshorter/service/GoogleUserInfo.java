package com.urlshorter.service;

public record GoogleUserInfo(
        String sub,
        String email,
        String name,
        boolean emailVerified
) {
}
