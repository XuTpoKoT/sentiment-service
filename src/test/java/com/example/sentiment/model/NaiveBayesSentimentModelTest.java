package com.example.sentiment.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NaiveBayesSentimentModelTest {

    private NaiveBayesSentimentModel model;

    @BeforeEach
    void setUp() {
        model = new NaiveBayesSentimentModel();
        model.train();
    }

    @Test
    void classifiesPositiveText() {
        assertThat(model.predict("I love this amazing and wonderful product").label())
                .isEqualTo("POSITIVE");
    }

    @Test
    void classifiesNegativeText() {
        assertThat(model.predict("This is a terrible awful and disappointing experience").label())
                .isEqualTo("NEGATIVE");
    }

    @Test
    void rejectsTextWithoutTokens() {
        assertThatThrownBy(() -> model.predict("!!!"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exposesTrainingMetadata() {
        assertThat(model.info().trainingSamples()).isPositive();
        assertThat(model.info().vocabularySize()).isPositive();
        assertThat(model.info().trainingAccuracy()).isBetween(0.0, 1.0);
    }
}
