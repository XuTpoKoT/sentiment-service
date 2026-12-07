package com.example.sentiment.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class TextTokenizer {

    private static final int MIN_TOKEN_LENGTH = 2;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "but", "is", "are", "was", "were",
            "be", "been", "being", "to", "of", "in", "on", "for", "with",
            "at", "by", "from", "as", "it", "its", "this", "that", "these",
            "those", "i", "you", "he", "she", "we", "they", "my", "your",
            "our", "their", "me", "him", "her", "us", "them"
    );

    private TextTokenizer() {
    }

    public static List<String> tokenize(String text) {
        if (text == null) {
            return List.of();
        }
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        if (normalized.isEmpty()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String token : normalized.split("\\s+")) {
            if (token.length() >= MIN_TOKEN_LENGTH && !STOP_WORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }
}
