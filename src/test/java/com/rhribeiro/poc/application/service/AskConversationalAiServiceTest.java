package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.port.out.ConversationalChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.ConversationId;
import com.rhribeiro.poc.domain.model.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AskConversationalAiServiceTest {
    @Mock
    private ConversationalChatModelPort modelPort;

    @Test
    void delegatesConversationAndMessageToPort() {
        var conversationId = new ConversationId("session-42");
        var message = new Message("What is my name?");
        var response = new AiResponse("Your name is Renan");
        when(modelPort.generate(conversationId, message)).thenReturn(response);

        assertThat(new AskConversationalAiService(modelPort).ask(conversationId, message)).isSameAs(response);
    }

    @Test
    void clearsOnlyRequestedConversation() {
        var conversationId = new ConversationId("session-42");

        new AskConversationalAiService(modelPort).clear(conversationId);

        verify(modelPort).clear(conversationId);
    }
}
