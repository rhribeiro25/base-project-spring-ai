package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.in.AskStructuredAiUseCase;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;
import java.util.Objects;

public class AskStructuredAiService implements AskStructuredAiUseCase {
    private final StructuredChatModelPort structuredChatModelPort;

    public AskStructuredAiService(StructuredChatModelPort structuredChatModelPort) {
        this.structuredChatModelPort = Objects.requireNonNull(structuredChatModelPort);
    }

    @Override
    public StructuredAiResponse askStructured(Message message) {
        return structuredChatModelPort.generateStructured(Objects.requireNonNull(message));
    }
}
