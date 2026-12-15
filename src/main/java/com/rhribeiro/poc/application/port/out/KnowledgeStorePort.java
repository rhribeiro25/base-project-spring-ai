package com.rhribeiro.poc.application.port.out;

import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;

public interface KnowledgeStorePort {
    int replace(KnowledgeDocument document);

    List<KnowledgeChunk> search(RagQuestion question);
}
