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
    private final Map<String, Object> systemVariables;

    public ChatPromptFactory(
            @Value("${app.ai.prompts.system}") Resource systemPrompt,
            @Value("${app.ai.prompts.user}") Resource userPrompt,
            @Value("${app.ai.prompts.assistant-name}") String assistantName,
            @Value("${app.ai.prompts.response-style}") String responseStyle) {
        this.systemPromptTemplate = new SystemPromptTemplate(systemPrompt);
        this.userPromptTemplate = new PromptTemplate(userPrompt);
        this.systemVariables = Map.of(
                "assistantName", requireText(assistantName, "assistant name"),
                "responseStyle", requireText(responseStyle, "response style"));
    }

    public Prompt create(Message message) {
        var variables = Map.<String, Object>of(
                "question", message.content(),
                "context", message.context().isBlank() ? NO_CONTEXT : message.context());
        return new Prompt(
                systemPromptTemplate.createMessage(systemVariables),
                userPromptTemplate.createMessage(variables));
    }

    private static String requireText(String value, String propertyName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(propertyName + " cannot be blank");
        }
        return value.strip();
    }
}
