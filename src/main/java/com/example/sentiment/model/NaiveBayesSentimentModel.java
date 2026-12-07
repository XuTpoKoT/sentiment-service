package com.example.sentiment.model;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Multinomial Naive Bayes sentiment classifier trained at startup on an
 * embedded labeled corpus. This is a genuine (classical) machine-learning
 * model that runs fully offline inside the container.
 */
@Component
public class NaiveBayesSentimentModel implements SentimentModel {

    private static final String TRAINING_RESOURCE = "/training-data.csv";
    private static final double SMOOTHING = 1.0;
    private static final String VERSION = "1.0.0";

    private final List<String> classes = List.of("POSITIVE", "NEGATIVE");
    private final Map<String, Integer> documentCounts = new HashMap<>();
    private final Map<String, Map<String, Integer>> tokenCounts = new HashMap<>();
    private final Map<String, Integer> totalTokens = new HashMap<>();
    private final Set<String> vocabulary = new TreeSet<>();
    private final Map<String, Double> logPriors = new HashMap<>();

    private int trainingSamples;
    private double trainingAccuracy;

    @PostConstruct
    public void train() {
        List<LabeledText> samples = loadCorpus();
        if (samples.isEmpty()) {
            throw new IllegalStateException("Training corpus is empty: " + TRAINING_RESOURCE);
        }

        classes.forEach(c -> {
            documentCounts.put(c, 0);
            tokenCounts.put(c, new HashMap<>());
            totalTokens.put(c, 0);
        });

        int totalDocuments = samples.size();
        for (LabeledText sample : samples) {
            documentCounts.merge(sample.label(), 1, Integer::sum);
            Map<String, Integer> counts = tokenCounts.get(sample.label());
            for (String token : TextTokenizer.tokenize(sample.text())) {
                counts.merge(token, 1, Integer::sum);
                totalTokens.merge(sample.label(), 1, Integer::sum);
                vocabulary.add(token);
            }
        }

        logPriors.clear();
        for (String c : classes) {
            logPriors.put(c, Math.log((double) documentCounts.get(c) / totalDocuments));
        }

        trainingSamples = totalDocuments;
        trainingAccuracy = evaluate(samples);
    }

    @Override
    public Prediction predict(String text) {
        List<String> tokens = TextTokenizer.tokenize(text);
        if (tokens.isEmpty()) {
            throw new IllegalArgumentException("Text does not contain any analyzable tokens");
        }

        Map<String, Double> logScores = new HashMap<>();
        int vocabularySize = vocabulary.size();
        for (String c : classes) {
            Map<String, Integer> counts = tokenCounts.get(c);
            double denominator = totalTokens.get(c) + SMOOTHING * vocabularySize;
            double score = logPriors.get(c);
            for (String token : tokens) {
                int count = counts.getOrDefault(token, 0);
                score += Math.log((count + SMOOTHING) / denominator);
            }
            logScores.put(c, score);
        }

        double max = logScores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        Map<String, Double> probabilities = new LinkedHashMap<>();
        double sum = 0.0;
        for (String c : classes) {
            double value = Math.exp(logScores.get(c) - max);
            probabilities.put(c, value);
            sum += value;
        }
        for (String c : classes) {
            probabilities.put(c, probabilities.get(c) / sum);
        }

        String best = classes.stream()
                .max(Comparator.comparingDouble(probabilities::get))
                .orElse("POSITIVE");
        return new Prediction(best, probabilities.get(best), probabilities);
    }

    @Override
    public ModelInfo info() {
        return new ModelInfo(
                "Multinomial Naive Bayes (Laplace smoothing)",
                List.copyOf(classes),
                vocabulary.size(),
                trainingSamples,
                trainingAccuracy,
                VERSION
        );
    }

    private double evaluate(List<LabeledText> samples) {
        int correct = 0;
        for (LabeledText sample : samples) {
            if (predict(sample.text()).label().equals(sample.label())) {
                correct++;
            }
        }
        return (double) correct / samples.size();
    }

    private List<LabeledText> loadCorpus() {
        InputStream stream = NaiveBayesSentimentModel.class.getResourceAsStream(TRAINING_RESOURCE);
        if (stream == null) {
            throw new IllegalStateException("Missing training resource: " + TRAINING_RESOURCE);
        }
        List<LabeledText> samples = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int separator = line.indexOf('|');
                if (separator < 0) {
                    continue;
                }
                String label = line.substring(0, separator).trim().toUpperCase(Locale.ROOT);
                String text = line.substring(separator + 1).trim();
                if (classes.contains(label) && !text.isEmpty()) {
                    samples.add(new LabeledText(label, text));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read training resource", e);
        }
        return samples;
    }

    private record LabeledText(String label, String text) {
    }
}
