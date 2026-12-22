package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.in.AskAiUseCase;
import com.rhribeiro.poc.application.port.in.AskStructuredAiUseCase;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.error.GlobalExceptionHandler;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChatControllerTest {
    private AskAiUseCase useCase;
    private AskStructuredAiUseCase structuredUseCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = mock(AskAiUseCase.class);
        structuredUseCase = mock(AskStructuredAiUseCase.class);
        mvc = MockMvcBuilders.standaloneSetup(new ChatController(useCase, structuredUseCase, new ChatRestMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void returnsGeneratedAnswer() throws Exception {
        when(useCase.ask(new Message("Hello"))).thenReturn(new AiResponse("Hello Renan"));
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Hello Renan"));
        verify(useCase).ask(new Message("Hello"));
    }

    @Test
    void mapsOptionalContextToDomain() throws Exception {
        var message = new Message("Which plan applies?", "Customer tier: premium");
        when(useCase.ask(message)).thenReturn(new AiResponse("The premium plan applies"));
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"message":"Which plan applies?","context":"Customer tier: premium"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("The premium plan applies"));
        verify(useCase).ask(message);
    }

    @Test
    void returnsGeneratedStructuredAnswer() throws Exception {
        var message = new Message("Explain SOLID");
        when(structuredUseCase.askStructured(message)).thenReturn(new StructuredAiResponse(
                "SOLID improves maintainability", List.of("Keep responsibilities focused", "Depend on abstractions")));

        mvc.perform(post("/api/v1/chat/structured").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Explain SOLID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("SOLID improves maintainability"))
                .andExpect(jsonPath("$.keyPoints[0]").value("Keep responsibilities focused"))
                .andExpect(jsonPath("$.keyPoints[1]").value("Depend on abstractions"));
        verify(structuredUseCase).askStructured(message);
    }

    @Test
    void rejectsInvalidStructuredRequestBeforeCallingUseCase() throws Exception {
        mvc.perform(post("/api/v1/chat/structured").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(useCase, structuredUseCase);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"message\":null}", "{\"message\":\" \"}", "{", ""})
    void rejectsInvalidRequestsBeforeCallingUseCase(String json) throws Exception {
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(useCase, structuredUseCase);
    }

    @Test
    void rejectsOversizedMessage() throws Exception {
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + "a".repeat(16001) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    void rejectsOversizedContext() throws Exception {
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Hello\",\"context\":\"" + "a".repeat(8001) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    void hidesProviderFailureDetails() throws Exception {
        when(useCase.ask(any())).thenThrow(new AiProviderException("Sensitive upstream details", null));
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("AI provider unavailable or returned an invalid response"))
                .andExpect(jsonPath("$.details").isEmpty());
    }
}
