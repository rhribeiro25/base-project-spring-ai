package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.port.in.AskConversationalAiUseCase;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.api.ConversationMemoryApi;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ConversationMemoryController implements ConversationMemoryApi {
    private final AskConversationalAiUseCase useCase;
    private final ChatRestMapper mapper;

    @Override
    public ChatResponse conversationalChat(String conversationId, ChatRequest request) {
        return mapper.toResponse(useCase.ask(
                mapper.toConversationId(conversationId), mapper.toDomain(request)));
    }

    @Override
    public void clearConversationMemory(String conversationId) {
        useCase.clear(mapper.toConversationId(conversationId));
    }
}
