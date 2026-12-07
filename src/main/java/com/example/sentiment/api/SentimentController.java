package com.example.sentiment.api;

import com.example.sentiment.api.dto.ModelInfoResponse;
import com.example.sentiment.api.dto.SentimentRequest;
import com.example.sentiment.api.dto.SentimentResponse;
import com.example.sentiment.model.SentimentModel;
import com.example.sentiment.model.TextTokenizer;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SentimentController {

    private final SentimentModel model;
    private final MeterRegistry meterRegistry;

    public SentimentController(SentimentModel model, MeterRegistry meterRegistry) {
        this.model = model;
        this.meterRegistry = meterRegistry;
    }

    @PostMapping("/sentiment")
    public SentimentResponse analyze(@Valid @RequestBody SentimentRequest request) {
        SentimentModel.Prediction prediction = model.predict(request.text());
        meterRegistry.counter("sentiment_predictions_total", "label", prediction.label()).increment();

        List<String> tokens = TextTokenizer.tokenize(request.text());
        return new SentimentResponse(
                request.text(),
                prediction.label(),
                prediction.confidence(),
                prediction.probabilities(),
                tokens,
                tokens.size()
        );
    }

    @GetMapping("/sentiment/model")
    public ModelInfoResponse modelInfo() {
        SentimentModel.ModelInfo info = model.info();
        return new ModelInfoResponse(
                info.algorithm(),
                info.classes(),
                info.vocabularySize(),
                info.trainingSamples(),
                info.trainingAccuracy(),
                info.version()
        );
    }
}
