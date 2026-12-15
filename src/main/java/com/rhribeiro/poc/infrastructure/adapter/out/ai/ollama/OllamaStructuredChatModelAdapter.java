package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt.ChatPromptFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class OllamaStructuredChatModelAdapter implements StructuredChatModelPort {
    private final ChatClient chatClient;
    private final ChatPromptFactory promptFactory;

    public OllamaStructuredChatModelAdapter(ChatClient.Builder builder, ChatPromptFactory promptFactory) {
        this.chatClient = builder.build();
        this.promptFactory = promptFactory;
    }

    @Override
    public StructuredAiResponse generateStructured(Message message) {
        try {
            var response = chatClient.prompt(promptFactory.create(message)).call().entity(StructuredModelResponse.class);
            if (response == null) {
                throw new IllegalArgumentException("AI provider returned no structured response");
            }
            return new StructuredAiResponse(response.answer(), response.keyPoints());
        } catch (RuntimeException exception) {
            throw new AiProviderException("AI provider could not generate a structured response", exception);
        }
    }
}
