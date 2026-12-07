package com.example.sentiment.model;

import java.util.List;
import java.util.Map;

public interface SentimentModel {

    Prediction predict(String text);

    ModelInfo info();

    record Prediction(String label, double confidence, Map<String, Double> probabilities) {
    }

    record ModelInfo(String algorithm,
                     List<String> classes,
                     int vocabularySize,
                     int trainingSamples,
                     double trainingAccuracy,
                     String version) {
    }
}
