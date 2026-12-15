package com.rhribeiro.poc.domain.model;

public record KnowledgeDocument(String source, String content) {
    private static final int MAX_SOURCE_LENGTH = 255;
    private static final int MIN_CONTENT_LENGTH = 50;
    private static final int MAX_CONTENT_LENGTH = 100_000;
    private static final String SOURCE_PATTERN = "[A-Za-z0-9][A-Za-z0-9._:/ -]*";

    public KnowledgeDocument {
        source = requireText(source, "Knowledge source cannot be blank");
        content = requireText(content, "Knowledge content cannot be blank");
        if (source.length() > MAX_SOURCE_LENGTH) {
            throw new IllegalArgumentException("Knowledge source cannot exceed 255 characters");
        }
        if (!source.matches(SOURCE_PATTERN)) {
            throw new IllegalArgumentException("Knowledge source contains unsupported characters");
        }
        if (content.length() < MIN_CONTENT_LENGTH || content.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("Knowledge content must contain between 50 and 100000 characters");
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.strip();
    }
}
