package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.in.IngestKnowledgeUseCase;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagIngestionResult;
import java.util.Objects;

public class KnowledgeIngestionService implements IngestKnowledgeUseCase {
    private final KnowledgeStorePort knowledgeStorePort;

    public KnowledgeIngestionService(KnowledgeStorePort knowledgeStorePort) {
        this.knowledgeStorePort = Objects.requireNonNull(knowledgeStorePort);
    }

    @Override
    public RagIngestionResult ingest(KnowledgeDocument document) {
        KnowledgeDocument requiredDocument = Objects.requireNonNull(document);
        return new RagIngestionResult(requiredDocument.source(), knowledgeStorePort.replace(requiredDocument));
    }
}
