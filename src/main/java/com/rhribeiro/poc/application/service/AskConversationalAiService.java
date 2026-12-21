package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.in.AskConversationalAiUseCase;
import com.rhribeiro.poc.application.port.out.ConversationalChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;
import java.util.Objects;

public class AskConversationalAiService implements AskConversationalAiUseCase {
    private final ConversationalChatModelPort conversationalChatModelPort;

    public AskConversationalAiService(ConversationalChatModelPort conversationalChatModelPort) {
        this.conversationalChatModelPort = Objects.requireNonNull(conversationalChatModelPort);
    }

    @Override
    public AiResponse ask(ConversationId conversationId, Message message) {
        return conversationalChatModelPort.generate(
                Objects.requireNonNull(conversationId), Objects.requireNonNull(message));
    }

    @Override
    public void clear(ConversationId conversationId) {
        conversationalChatModelPort.clear(Objects.requireNonNull(conversationId));
    }
}
