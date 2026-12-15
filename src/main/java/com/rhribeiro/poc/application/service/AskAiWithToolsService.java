package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.in.AskAiWithToolsUseCase;
import com.rhribeiro.poc.application.port.out.ToolCallingChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import java.util.Objects;

public class AskAiWithToolsService implements AskAiWithToolsUseCase {
    private final ToolCallingChatModelPort toolCallingChatModelPort;

    public AskAiWithToolsService(ToolCallingChatModelPort toolCallingChatModelPort) {
        this.toolCallingChatModelPort = Objects.requireNonNull(toolCallingChatModelPort);
    }

    @Override
    public AiResponse askWithTools(Message message) {
        return toolCallingChatModelPort.generateWithTools(Objects.requireNonNull(message));
    }
}
