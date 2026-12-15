package com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper;

import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagAnswer;
import com.rhribeiro.poc.domain.model.RagIngestionResult;
import com.rhribeiro.poc.domain.model.RagQuestion;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagAnswerResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagDocumentRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagIngestionResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagQuestionRequest;
import java.util.LinkedHashSet;
import org.springframework.stereotype.Component;

@Component
public class RagRestMapper {
    public KnowledgeDocument toDomain(RagDocumentRequest request) {
        return new KnowledgeDocument(request.getSource(), request.getContent());
    }

    public RagQuestion toDomain(RagQuestionRequest request) {
        return new RagQuestion(request.getQuestion());
    }

    public RagIngestionResponse toResponse(RagIngestionResult result) {
        return new RagIngestionResponse(result.source(), result.chunks());
    }

    public RagAnswerResponse toResponse(RagAnswer answer) {
        return new RagAnswerResponse(answer.answer(), new LinkedHashSet<>(answer.sources()));
    }
}
