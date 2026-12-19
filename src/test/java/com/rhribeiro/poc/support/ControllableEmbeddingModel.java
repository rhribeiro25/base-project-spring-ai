package com.rhribeiro.poc.support;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

public final class ControllableEmbeddingModel implements EmbeddingModel {
    public static final int DIMENSIONS = 768;

    private final AtomicBoolean failing = new AtomicBoolean();

    public void fail() {
        failing.set(true);
    }

    public void resume() {
        failing.set(false);
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        requireAvailable();
        var embeddings = new ArrayList<Embedding>();
        for (int index = 0; index < request.getInstructions().size(); index++) {
            embeddings.add(new Embedding(vectorFor(request.getInstructions().get(index)), index));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        requireAvailable();
        return vectorFor(document.getText());
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private void requireAvailable() {
        if (failing.get()) {
            throw new IllegalStateException("Simulated embedding failure");
        }
    }

    private static float[] vectorFor(String text) {
        float[] vector = new float[DIMENSIONS];
        String normalized = text.toLowerCase();
        if (normalized.contains("refund")) {
            vector[0] = 1;
        } else if (normalized.contains("warranty")) {
            vector[1] = 1;
        } else if (normalized.contains("shipping") || normalized.contains("parcel")) {
            vector[2] = 1;
        } else {
            vector[3] = 1;
        }
        return vector;
    }
}
