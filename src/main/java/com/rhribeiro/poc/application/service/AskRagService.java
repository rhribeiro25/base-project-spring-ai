package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.in.AskRagUseCase;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.RagAnswer;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;
import java.util.Objects;

public class AskRagService implements AskRagUseCase {
    static final String INSUFFICIENT_SOURCES =
            "The indexed sources do not contain enough information to answer this question.";

    private final KnowledgeStorePort knowledgeStorePort;
    private final RagModelPort ragModelPort;

    public AskRagService(KnowledgeStorePort knowledgeStorePort, RagModelPort ragModelPort) {
        this.knowledgeStorePort = Objects.requireNonNull(knowledgeStorePort);
        this.ragModelPort = Objects.requireNonNull(ragModelPort);
    }

    @Override
    public RagAnswer ask(RagQuestion question) {
        RagQuestion requiredQuestion = Objects.requireNonNull(question);
        List<KnowledgeChunk> chunks = List.copyOf(knowledgeStorePort.search(requiredQuestion));
        if (chunks.isEmpty()) {
            return new RagAnswer(INSUFFICIENT_SOURCES, List.of());
        }

        var response = ragModelPort.generate(requiredQuestion, chunks);
        List<String> sources = chunks.stream().map(KnowledgeChunk::source).distinct().toList();
        return new RagAnswer(response.content(), sources);
    }
}
