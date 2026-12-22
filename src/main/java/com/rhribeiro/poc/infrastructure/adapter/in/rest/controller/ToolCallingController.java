package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.port.in.AskAiWithToolsUseCase;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.api.ToolCallingApi;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ToolCallingController implements ToolCallingApi {
    private final AskAiWithToolsUseCase askAiWithToolsUseCase;
    private final ChatRestMapper mapper;

    @Override
    public ChatResponse chatWithTools(ChatRequest request) {
        return mapper.toResponse(askAiWithToolsUseCase.askWithTools(mapper.toDomain(request)));
    }
}
