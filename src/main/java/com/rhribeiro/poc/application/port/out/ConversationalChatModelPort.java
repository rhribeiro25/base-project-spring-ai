package com.rhribeiro.poc.application.port.out;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;

public interface ConversationalChatModelPort {
    AiResponse generate(ConversationId conversationId, Message message);

    void clear(ConversationId conversationId);
}
