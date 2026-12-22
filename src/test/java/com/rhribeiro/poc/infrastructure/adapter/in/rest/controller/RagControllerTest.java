package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.in.AskRagUseCase;
import com.rhribeiro.poc.application.port.in.IngestKnowledgeUseCase;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagAnswer;
import com.rhribeiro.poc.domain.model.RagIngestionResult;
import com.rhribeiro.poc.domain.model.RagQuestion;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.error.GlobalExceptionHandler;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.RagRestMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RagControllerTest {
    private IngestKnowledgeUseCase ingestUseCase;
    private AskRagUseCase askUseCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ingestUseCase = mock(IngestKnowledgeUseCase.class);
        askUseCase = mock(AskRagUseCase.class);
        mvc = MockMvcBuilders.standaloneSetup(new RagController(ingestUseCase, askUseCase, new RagRestMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void ingestsDocumentAndReturnsChunkCount() throws Exception {
        var document = new KnowledgeDocument(
                "policy.md", "Customers may request a refund within 30 days with a valid purchase receipt.");
        when(ingestUseCase.ingest(document)).thenReturn(new RagIngestionResult("policy.md", 2));

        mvc.perform(post("/api/v1/rag/documents").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"source":"policy.md","content":
                        "Customers may request a refund within 30 days with a valid purchase receipt."}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("policy.md"))
                .andExpect(jsonPath("$.chunks").value(2));
        verify(ingestUseCase).ingest(document);
    }

    @Test
    void returnsGroundedAnswerAndSources() throws Exception {
        var question = new RagQuestion("What is the refund window?");
        when(askUseCase.ask(question)).thenReturn(
                new RagAnswer("The refund window is 30 days.", List.of("policy.md")));

        mvc.perform(post("/api/v1/rag/ask").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is the refund window?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("The refund window is 30 days."))
                .andExpect(jsonPath("$.sources[0]").value("policy.md"));
        verify(askUseCase).ask(question);
    }

    @Test
    void rejectsInvalidDocumentBeforeIngestion() throws Exception {
        mvc.perform(post("/api/v1/rag/documents").contentType(MediaType.APPLICATION_JSON)
                .content("{\"source\":\"policy.md\",\"content\":\"too short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(ingestUseCase, askUseCase);
    }

    @Test
    void hidesRetrievalFailureDetails() throws Exception {
        when(askUseCase.ask(any())).thenThrow(new AiProviderException("Sensitive embedding details", null));

        mvc.perform(post("/api/v1/rag/ask").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is the refund window?\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message")
                        .value("AI provider unavailable or returned an invalid response"))
                .andExpect(jsonPath("$.details").isEmpty());
    }
}
