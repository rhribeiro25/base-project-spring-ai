package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.in.AskConversationalAiUseCase;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.error.GlobalExceptionHandler;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ConversationMemoryControllerTest {
    private AskConversationalAiUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = mock(AskConversationalAiUseCase.class);
        mvc = MockMvcBuilders.standaloneSetup(
                        new ConversationMemoryController(useCase, new ChatRestMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void continuesRequestedConversation() throws Exception {
        var conversationId = new ConversationId("session-42");
        var message = new Message("What is my name?");
        when(useCase.ask(conversationId, message)).thenReturn(new AiResponse("Your name is Renan"));

        mvc.perform(post("/api/v1/chat/conversations/session-42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is my name?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Your name is Renan"));
        verify(useCase).ask(conversationId, message);
    }

    @Test
    void clearsRequestedConversationIdempotently() throws Exception {
        mvc.perform(delete("/api/v1/chat/conversations/session-42"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(useCase).clear(new ConversationId("session-42"));
    }

    @Test
    void rejectsInvalidRequestBeforeCallingUseCase() throws Exception {
        mvc.perform(post("/api/v1/chat/conversations/session-42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    void rejectsInvalidConversationIdentifier() throws Exception {
        mvc.perform(post("/api/v1/chat/conversations/-invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    void hidesProviderFailureDetails() throws Exception {
        when(useCase.ask(any(), any())).thenThrow(new AiProviderException("Sensitive details", null));

        mvc.perform(post("/api/v1/chat/conversations/session-42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message")
                        .value("AI provider unavailable or returned an invalid response"))
                .andExpect(jsonPath("$.details").isEmpty());
    }
}
