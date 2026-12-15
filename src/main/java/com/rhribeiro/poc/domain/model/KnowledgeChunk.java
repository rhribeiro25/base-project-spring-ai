package com.rhribeiro.poc.domain.model;

public record KnowledgeChunk(String source, String content) {
    public KnowledgeChunk {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Knowledge chunk source cannot be blank");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Knowledge chunk content cannot be blank");
        }
        source = source.strip();
        content = content.strip();
    }
}
