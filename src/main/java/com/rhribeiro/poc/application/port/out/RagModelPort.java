package com.rhribeiro.poc.application.port.out;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;

public interface RagModelPort {
    AiResponse generate(RagQuestion question, List<KnowledgeChunk> chunks);
}
