package com.urlshorter.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AuthRegisterRequest(
        @NotBlank(message = "Username is required.")
        @Size(min = 3, max = 64, message = "Username must be 3-64 characters.")
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Username may contain only letters, digits, '.', '-', '_'.")
        String username,

        @NotBlank(message = "Email is required.")
        @Email(message = "Please enter a valid email address.")
        @Size(max = 160, message = "Email must not exceed 160 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 100, message = "Password must be 8-100 characters.")
        String password
) {
}
