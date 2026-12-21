package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.ConversationalChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt.ChatPromptFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

@Component
public class OllamaConversationalChatModelAdapter implements ConversationalChatModelPort {
    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final ChatPromptFactory promptFactory;

    public OllamaConversationalChatModelAdapter(
            ChatClient.Builder builder, ChatMemory chatMemory, ChatPromptFactory promptFactory) {
        this.chatClient = builder
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        this.chatMemory = chatMemory;
        this.promptFactory = promptFactory;
    }

    @Override
    public AiResponse generate(ConversationId conversationId, Message message) {
        try {
            String content = chatClient.prompt(promptFactory.create(message))
                    .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId.value()))
                    .call()
                    .content();
            return new AiResponse(content);
        } catch (RuntimeException exception) {
            throw new AiProviderException("AI provider could not generate a conversational response", exception);
        }
    }

    @Override
    public void clear(ConversationId conversationId) {
        chatMemory.clear(conversationId.value());
    }
}
