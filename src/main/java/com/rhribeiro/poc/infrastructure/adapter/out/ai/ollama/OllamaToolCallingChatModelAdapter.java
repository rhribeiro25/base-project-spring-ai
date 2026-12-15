package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.ToolCallingChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt.ChatPromptFactory;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.tool.ReadOnlyAssistantTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class OllamaToolCallingChatModelAdapter implements ToolCallingChatModelPort {
    private final ChatClient chatClient;
    private final ChatPromptFactory promptFactory;
    private final ReadOnlyAssistantTools tools;

    public OllamaToolCallingChatModelAdapter(
            ChatClient.Builder builder, ChatPromptFactory promptFactory, ReadOnlyAssistantTools tools) {
        this.chatClient = builder.build();
        this.promptFactory = promptFactory;
        this.tools = tools;
    }

    @Override
    public AiResponse generateWithTools(Message message) {
        try {
            String content = chatClient.prompt(promptFactory.create(message)).tools(tools).call().content();
            return new AiResponse(content);
        } catch (RuntimeException exception) {
            throw new AiProviderException("AI provider could not generate a response with tools", exception);
        }
    }
}
