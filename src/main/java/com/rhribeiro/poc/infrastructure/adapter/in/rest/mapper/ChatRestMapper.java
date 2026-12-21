package com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatRequest;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.ChatResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.generated.model.StructuredChatResponse;
import org.springframework.stereotype.Component;

@Component
public class ChatRestMapper {
    public ConversationId toConversationId(String value) {
        return new ConversationId(value);
    }

    public Message toDomain(ChatRequest request) {
        return new Message(request.getMessage(), request.getContext());
    }

    public ChatResponse toResponse(AiResponse response) {
        return new ChatResponse(response.content());
    }

    public StructuredChatResponse toResponse(StructuredAiResponse response) {
        return new StructuredChatResponse(response.answer(), response.keyPoints());
    }
}
