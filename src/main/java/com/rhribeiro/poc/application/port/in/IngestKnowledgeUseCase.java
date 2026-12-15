package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagIngestionResult;

public interface IngestKnowledgeUseCase {
    RagIngestionResult ingest(KnowledgeDocument document);
}
