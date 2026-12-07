package com.example.sentiment.api.dto;

import java.util.List;

public record ModelInfoResponse(
        String algorithm,
        List<String> classes,
        int vocabularySize,
        int trainingSamples,
        double trainingAccuracy,
        String version) {
}
