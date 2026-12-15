package com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt;

import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class RagPromptFactory {
    private final SystemPromptTemplate systemPromptTemplate;
    private final PromptTemplate userPromptTemplate;

    public RagPromptFactory(
            @Value("${app.ai.rag.prompts.system}") Resource systemPrompt,
            @Value("${app.ai.rag.prompts.user}") Resource userPrompt) {
        this.systemPromptTemplate = new SystemPromptTemplate(systemPrompt);
        this.userPromptTemplate = new PromptTemplate(userPrompt);
    }

    public Prompt create(RagQuestion question, List<KnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            throw new IllegalArgumentException("RAG prompt requires retrieved chunks");
        }
        var variables = Map.<String, Object>of(
                "question", question.content(),
                "retrievedContext", formatChunks(chunks));
        return new Prompt(systemPromptTemplate.createMessage(), userPromptTemplate.createMessage(variables));
    }

    private static String formatChunks(List<KnowledgeChunk> chunks) {
        return IntStream.range(0, chunks.size())
                .mapToObj(index -> """
                        RETRIEVED_CHUNK_%d_BEGIN
                        SOURCE: %s
                        CONTENT:
                        %s
                        RETRIEVED_CHUNK_%d_END
                        """.formatted(index + 1, chunks.get(index).source(), chunks.get(index).content(), index + 1))
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElseThrow();
    }
}
