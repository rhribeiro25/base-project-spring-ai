package com.rhribeiro.poc.domain.model;

public record RagIngestionResult(String source, int chunks) {
    public RagIngestionResult {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Ingestion source cannot be blank");
        }
        if (chunks < 1) {
            throw new IllegalArgumentException("Ingestion must create at least one chunk");
        }
        source = source.strip();
    }
}
