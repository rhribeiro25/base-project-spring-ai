package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;

public interface AskConversationalAiUseCase {
    AiResponse ask(ConversationId conversationId, Message message);

    void clear(ConversationId conversationId);
}
