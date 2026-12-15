package com.rhribeiro.poc.domain.model;

import java.util.List;
import java.util.Objects;

public record RagAnswer(String answer, List<String> sources) {
    public RagAnswer {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("RAG answer cannot be blank");
        }
        answer = answer.strip();
        Objects.requireNonNull(sources, "RAG answer sources cannot be null");
        sources = sources.stream().map(RagAnswer::requireSource).distinct().toList();
    }

    private static String requireSource(String source) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("RAG answer sources cannot contain blank values");
        }
        return source.strip();
    }
}
