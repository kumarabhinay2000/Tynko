package com.urlshorter.dto;

public record OtpMessageResponse(
        String message,
        String email
) {
}
