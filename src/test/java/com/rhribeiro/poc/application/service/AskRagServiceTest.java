package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.KnowledgeChunk;
import com.rhribeiro.poc.domain.model.RagQuestion;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AskRagServiceTest {
    @Mock
    private KnowledgeStorePort knowledgeStorePort;
    @Mock
    private RagModelPort ragModelPort;

    @Test
    void returnsDeterministicRefusalWithoutCallingModelWhenNothingIsRetrieved() {
        var question = new RagQuestion("What is the refund window?");
        when(knowledgeStorePort.search(question)).thenReturn(List.of());

        var answer = new AskRagService(knowledgeStorePort, ragModelPort).ask(question);

        assertThat(answer.answer()).isEqualTo(AskRagService.INSUFFICIENT_SOURCES);
        assertThat(answer.sources()).isEmpty();
        verifyNoInteractions(ragModelPort);
    }

    @Test
    void generatesGroundedAnswerAndReturnsDistinctRetrievedSources() {
        var question = new RagQuestion("What is the refund window?");
        var chunks = List.of(
                new KnowledgeChunk("policy.md", "The refund window is 30 days."),
                new KnowledgeChunk("faq.md", "A receipt is required."),
                new KnowledgeChunk("policy.md", "Refunds return to the original payment method."));
        when(knowledgeStorePort.search(question)).thenReturn(chunks);
        when(ragModelPort.generate(question, chunks)).thenReturn(new AiResponse("The refund window is 30 days."));

        var answer = new AskRagService(knowledgeStorePort, ragModelPort).ask(question);

        assertThat(answer.answer()).isEqualTo("The refund window is 30 days.");
        assertThat(answer.sources()).containsExactly("policy.md", "faq.md");
    }

    @Test
    void propagatesRetrievalFailure() {
        var question = new RagQuestion("What is the refund window?");
        var failure = new AiProviderException("Embedding unavailable", new RuntimeException());
        when(knowledgeStorePort.search(question)).thenThrow(failure);

        assertThatThrownBy(() -> new AskRagService(knowledgeStorePort, ragModelPort).ask(question))
                .isSameAs(failure);
        verifyNoInteractions(ragModelPort);
    }
}
