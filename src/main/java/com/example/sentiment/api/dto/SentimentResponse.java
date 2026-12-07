package com.example.sentiment.api.dto;

import java.util.List;
import java.util.Map;

public record SentimentResponse(
        String text,
        String label,
        double confidence,
        Map<String, Double> probabilities,
        List<String> tokens,
        int tokenCount) {
}
