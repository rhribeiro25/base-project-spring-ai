package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.port.in.AskRagUseCase;
import com.rhribeiro.poc.application.port.in.IngestKnowledgeUseCase;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.api.RagApi;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagAnswerResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagDocumentRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagIngestionResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.RagQuestionRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.RagRestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RagController implements RagApi {
    private final IngestKnowledgeUseCase ingestKnowledgeUseCase;
    private final AskRagUseCase askRagUseCase;
    private final RagRestMapper mapper;

    @Override
    public RagIngestionResponse ingestDocument(RagDocumentRequest request) {
        return mapper.toResponse(ingestKnowledgeUseCase.ingest(mapper.toDomain(request)));
    }

    @Override
    public RagAnswerResponse askRag(RagQuestionRequest request) {
        return mapper.toResponse(askRagUseCase.ask(mapper.toDomain(request)));
    }
}
