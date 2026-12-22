package com.rhribeiro.poc.infrastructure.adapter.in.rest.controller;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.in.AskAiWithToolsUseCase;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.error.GlobalExceptionHandler;
import com.rhribeiro.poc.infrastructure.adapter.in.rest.mapper.ChatRestMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ToolCallingControllerTest {
    private AskAiWithToolsUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = mock(AskAiWithToolsUseCase.class);
        mvc = MockMvcBuilders.standaloneSetup(new ToolCallingController(useCase, new ChatRestMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void returnsAnswerGeneratedWithTools() throws Exception {
        var message = new Message("What is 12 multiplied by 4?");
        when(useCase.askWithTools(message)).thenReturn(new AiResponse("The result is 48."));

        mvc.perform(post("/api/v1/chat/tools").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is 12 multiplied by 4?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("The result is 48."));
        verify(useCase).askWithTools(message);
    }

    @Test
    void rejectsInvalidRequestBeforeCallingUseCase() throws Exception {
        mvc.perform(post("/api/v1/chat/tools").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(useCase);
    }

    @Test
    void hidesToolCallingFailureDetails() throws Exception {
        when(useCase.askWithTools(any())).thenThrow(new AiProviderException("Sensitive tool details", null));

        mvc.perform(post("/api/v1/chat/tools").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is today's date?\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message")
                        .value("AI provider unavailable or returned an invalid response"))
                .andExpect(jsonPath("$.details").isEmpty());
    }
}
