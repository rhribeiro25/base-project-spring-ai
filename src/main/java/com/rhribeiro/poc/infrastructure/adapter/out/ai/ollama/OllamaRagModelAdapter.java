package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.RagQuestion;
import com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt.RagPromptFactory;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class OllamaRagModelAdapter implements RagModelPort {
    private final ChatClient chatClient;
    private final RagPromptFactory promptFactory;

    public OllamaRagModelAdapter(ChatClient.Builder builder, RagPromptFactory promptFactory) {
        this.chatClient = builder.build();
        this.promptFactory = promptFactory;
    }

    @Override
    public AiResponse generate(RagQuestion question, List<KnowledgeChunk> chunks) {
        try {
            String content = chatClient.prompt(promptFactory.create(question, chunks)).call().content();
            return new AiResponse(content);
        } catch (RuntimeException exception) {
            throw new AiProviderException("AI provider could not generate a grounded response", exception);
        }
    }
}
