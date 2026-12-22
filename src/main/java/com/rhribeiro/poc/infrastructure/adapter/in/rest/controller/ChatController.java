package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.port.in.AskAiUseCase;
import com.rhribeiro.poc.application.port.in.AskStructuredAiUseCase;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.api.ChatApi;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.StructuredChatResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ChatController implements ChatApi {
    private final AskAiUseCase askAiUseCase;
    private final AskStructuredAiUseCase askStructuredAiUseCase;
    private final ChatRestMapper mapper;

    @Override
    public ChatResponse chat(ChatRequest request) {
        return mapper.toResponse(askAiUseCase.ask(mapper.toDomain(request)));
    }

    @Override
    public StructuredChatResponse structuredChat(ChatRequest request) {
        return mapper.toResponse(askStructuredAiUseCase.askStructured(mapper.toDomain(request)));
    }
}
