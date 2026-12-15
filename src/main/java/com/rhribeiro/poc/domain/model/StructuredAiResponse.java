package com.rhribeiro.poc.domain.model;

import java.util.List;
import java.util.Objects;

public record StructuredAiResponse(String answer, List<String> keyPoints) {
    private static final int MAX_KEY_POINTS = 10;

    public StructuredAiResponse {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("Structured AI response answer cannot be empty");
        }
        answer = answer.strip();
        Objects.requireNonNull(keyPoints, "Structured AI response key points cannot be null");
        if (keyPoints.isEmpty() || keyPoints.size() > MAX_KEY_POINTS) {
            throw new IllegalArgumentException("Structured AI response must contain between 1 and 10 key points");
        }
        keyPoints = keyPoints.stream().map(StructuredAiResponse::requireKeyPoint).toList();
    }

    private static String requireKeyPoint(String keyPoint) {
        if (keyPoint == null || keyPoint.isBlank()) {
            throw new IllegalArgumentException("Structured AI response key points cannot be empty");
        }
        return keyPoint.strip();
    }
}
