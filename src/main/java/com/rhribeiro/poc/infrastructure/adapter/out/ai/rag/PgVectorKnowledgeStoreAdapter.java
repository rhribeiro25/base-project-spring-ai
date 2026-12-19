package com.rhribeiro.poc.infrastructure.adapter.out.ai.rag;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PgVectorKnowledgeStoreAdapter implements KnowledgeStorePort {
    private static final String SOURCE_METADATA = "source";

    private final VectorStore vectorStore;
    private final TokenTextSplitter splitter;
    private final int topK;
    private final double similarityThreshold;

    public PgVectorKnowledgeStoreAdapter(
            VectorStore vectorStore,
            @Value("${app.ai.rag.top-k}") int topK,
            @Value("${app.ai.rag.similarity-threshold}") double similarityThreshold) {
        this.vectorStore = vectorStore;
        this.topK = requireTopK(topK);
        this.similarityThreshold = requireThreshold(similarityThreshold);
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(600)
                .withMinChunkSizeChars(50)
                .withMinChunkLengthToEmbed(5)
                .withMaxNumChunks(1_000)
                .withKeepSeparator(true)
                .build();
    }

    @Override
    @Transactional
    public int replace(KnowledgeDocument document) {
        try {
            var sourceDocument = new Document(document.content(), Map.of(SOURCE_METADATA, document.source()));
            List<Document> chunks = splitter.apply(List.of(sourceDocument));
            if (chunks.isEmpty()) {
                throw new IllegalArgumentException("Document splitting produced no chunks");
            }

            var sourceFilter = new FilterExpressionBuilder()
                    .eq(SOURCE_METADATA, document.source())
                    .build();
            vectorStore.delete(sourceFilter);
            vectorStore.add(chunks);
            return chunks.size();
        } catch (RuntimeException exception) {
            throw new AiProviderException("Knowledge document could not be embedded or stored", exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeChunk> search(RagQuestion question) {
        try {
            var request = SearchRequest.builder()
                    .query(question.content())
                    .topK(topK)
                    .similarityThreshold(similarityThreshold)
                    .build();
            return vectorStore.similaritySearch(request).stream()
                    .map(PgVectorKnowledgeStoreAdapter::toDomain)
                    .toList();
        } catch (RuntimeException exception) {
            throw new AiProviderException("Knowledge search could not be completed", exception);
        }
    }

    private static KnowledgeChunk toDomain(Document document) {
        Object source = document.getMetadata().get(SOURCE_METADATA);
        return new KnowledgeChunk(source == null ? "unknown" : source.toString(), document.getText());
    }

    private static int requireTopK(int value) {
        if (value < 1 || value > 20) {
            throw new IllegalArgumentException("RAG top-k must be between 1 and 20");
        }
        return value;
    }

    private static double requireThreshold(double value) {
        if (value < 0 || value > 1) {
            throw new IllegalArgumentException("RAG similarity threshold must be between 0 and 1");
        }
        return value;
    }
}
