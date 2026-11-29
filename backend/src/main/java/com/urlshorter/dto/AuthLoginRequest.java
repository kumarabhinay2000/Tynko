package com.urlshorter.dto;

import jakarta.validation.constraints.NotBlank;

public record AuthLoginRequest(
        @NotBlank(message = "Username or email is required.")
        String usernameOrEmail,

        @NotBlank(message = "Password is required.")
        String password
) {
}
