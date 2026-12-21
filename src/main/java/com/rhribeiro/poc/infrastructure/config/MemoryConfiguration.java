package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.application.port.in.AskConversationalAiUseCase;
import com.rhribeiro.poc.application.port.out.ConversationalChatModelPort;
import com.rhribeiro.poc.application.service.AskConversationalAiService;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class MemoryConfiguration {
    @Bean
    ChatMemory chatMemory(
            ChatMemoryRepository repository,
            @Value("${app.ai.memory.max-messages:20}") int maxMessages) {
        if (maxMessages < 2 || maxMessages > 100) {
            throw new IllegalArgumentException("Chat memory max messages must be between 2 and 100");
        }
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(maxMessages)
                .build();
    }

    @Bean
    AskConversationalAiUseCase askConversationalAiUseCase(
            ConversationalChatModelPort conversationalChatModelPort) {
        return new AskConversationalAiService(conversationalChatModelPort);
    }
}
