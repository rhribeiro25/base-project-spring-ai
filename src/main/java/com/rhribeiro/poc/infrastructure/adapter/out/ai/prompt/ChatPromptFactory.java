package com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt;

import com.rhribeiro.poc.domain.model.Message;
import java.util.Map;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class ChatPromptFactory {
    private static final String NO_CONTEXT = "No additional context was provided.";

    private final SystemPromptTemplate systemPromptTemplate;
    private final PromptTemplate userPromptTemplate;

    public ChatPromptFactory(
            @Value("${app.ai.prompts.system}") Resource systemPrompt,
            @Value("${app.ai.prompts.user}") Resource userPrompt) {
        this.systemPromptTemplate = new SystemPromptTemplate(systemPrompt);
        this.userPromptTemplate = new PromptTemplate(userPrompt);
    }

    public Prompt create(Message message) {
        var variables = Map.<String, Object>of(
                "question", message.content(),
                "context", message.context().isBlank() ? NO_CONTEXT : message.context());
        return new Prompt(
                systemPromptTemplate.createMessage(),
                userPromptTemplate.createMessage(variables));
    }
}
