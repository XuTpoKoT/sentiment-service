package com.example.sentiment.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SentimentRequest(
        @NotBlank(message = "text must not be blank")
        @Size(max = 5000, message = "text must be at most 5000 characters")
        String text) {
}
