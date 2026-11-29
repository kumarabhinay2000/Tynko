package com.urlshorter.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RagAskRequest(
        @NotBlank(message = "Please enter a search question.")
        @Size(max = 1000, message = "Question must not exceed 1000 characters.")
        String question,

        @Min(1)
        @Max(10)
        Integer topK
) {
}
