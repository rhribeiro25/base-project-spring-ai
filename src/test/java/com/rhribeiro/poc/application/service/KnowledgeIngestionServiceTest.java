package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeIngestionServiceTest {
    @Mock
    private KnowledgeStorePort knowledgeStorePort;

    @Test
    void returnsSourceAndStoredChunkCount() {
        var document = new KnowledgeDocument(
                "policy.md", "Customers may request a refund within 30 days with a valid purchase receipt.");
        when(knowledgeStorePort.replace(document)).thenReturn(2);

        var result = new KnowledgeIngestionService(knowledgeStorePort).ingest(document);

        assertThat(result.source()).isEqualTo("policy.md");
        assertThat(result.chunks()).isEqualTo(2);
        verify(knowledgeStorePort).replace(document);
    }
}
