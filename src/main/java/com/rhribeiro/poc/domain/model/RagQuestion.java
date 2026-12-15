package com.rhribeiro.poc.domain.model;

public record RagQuestion(String content) {
    private static final int MAX_LENGTH = 16_000;

    public RagQuestion {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("RAG question cannot be blank");
        }
        content = content.strip();
        if (content.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("RAG question cannot exceed 16000 characters");
        }
    }
}
