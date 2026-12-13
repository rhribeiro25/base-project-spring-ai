package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.ChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt.ChatPromptFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class OllamaChatModelAdapter implements ChatModelPort {
    private final ChatClient chatClient;
    private final ChatPromptFactory promptFactory;

    public OllamaChatModelAdapter(ChatClient.Builder builder, ChatPromptFactory promptFactory) {
        this.chatClient = builder.build();
        this.promptFactory = promptFactory;
    }

    @Override
    public AiResponse generate(Message message) {
        try {
            String content = chatClient.prompt(promptFactory.create(message)).call().content();
            return new AiResponse(content);
        } catch (RuntimeException exception) {
            throw new AiProviderException("AI provider could not generate a response", exception);
        }
    }
}
