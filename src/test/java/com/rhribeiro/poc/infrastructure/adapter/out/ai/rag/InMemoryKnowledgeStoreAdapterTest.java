package com.rhribeiro.poc.infrastructure.adapter.out.ai.rag;

import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryKnowledgeStoreAdapterTest {
    private InMemoryKnowledgeStoreAdapter adapter;

    @BeforeEach
    void setUp() {
        var vectorStore = SimpleVectorStore.builder(new KeywordEmbeddingModel()).build();
        adapter = new InMemoryKnowledgeStoreAdapter(vectorStore, 2, 0.7);
    }

    @Test
    void retrievesOnlySemanticallySimilarKnowledge() {
        adapter.replace(new KnowledgeDocument("refund-policy", "Refund requests are accepted within thirty days when the receipt is available."));
        adapter.replace(new KnowledgeDocument("shipping-guide", "Shipping normally takes five business days after the parcel leaves the warehouse."));

        var chunks = adapter.search(new RagQuestion("How can I request a refund?"));

        assertThat(chunks)
                .singleElement()
                .satisfies(chunk -> {
                    assertThat(chunk.source()).isEqualTo("refund-policy");
                    assertThat(chunk.content()).contains("Refund requests");
                });
    }

    @Test
    void replacingASourceRemovesItsPreviousChunks() {
        adapter.replace(new KnowledgeDocument("policy", "Refund requests are accepted within thirty days when the receipt is available."));
        adapter.replace(new KnowledgeDocument("policy", "Warranty service covers manufacturing defects for one full year after purchase."));

        assertThat(adapter.search(new RagQuestion("What is the refund policy?"))).isEmpty();
        assertThat(adapter.search(new RagQuestion("What does the warranty cover?")))
                .singleElement()
                .satisfies(chunk -> assertThat(chunk.source()).isEqualTo("policy"));
    }

    private static final class KeywordEmbeddingModel implements EmbeddingModel {
        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            var embeddings = request.getInstructions().stream()
                    .map(KeywordEmbeddingModel::vectorFor)
                    .map(vector -> new Embedding(vector, 0))
                    .toList();
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return vectorFor(document.getText());
        }

        @Override
        public int dimensions() {
            return 3;
        }

        private static float[] vectorFor(String text) {
            String normalized = text.toLowerCase();
            if (normalized.contains("refund")) {
                return new float[] {1, 0, 0};
            }
            if (normalized.contains("shipping") || normalized.contains("parcel")) {
                return new float[] {0, 1, 0};
            }
            return new float[] {0, 0, 1};
        }
    }
}
