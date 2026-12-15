package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.ToolCallingChatModelPort;
import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AskAiWithToolsServiceTest {
    @Mock
    private ToolCallingChatModelPort toolCallingChatModelPort;

    @Test
    void delegatesToToolCallingProviderIndependentPort() {
        var message = new Message("What is 12 multiplied by 4?");
        var response = new AiResponse("The result is 48.");
        when(toolCallingChatModelPort.generateWithTools(message)).thenReturn(response);

        assertThat(new AskAiWithToolsService(toolCallingChatModelPort).askWithTools(message)).isSameAs(response);
        verify(toolCallingChatModelPort).generateWithTools(message);
    }

    @Test
    void propagatesProviderFailure() {
        var message = new Message("What is today's date?");
        var failure = new AiProviderException("Unavailable", new RuntimeException());
        when(toolCallingChatModelPort.generateWithTools(message)).thenThrow(failure);

        assertThatThrownBy(() -> new AskAiWithToolsService(toolCallingChatModelPort).askWithTools(message))
                .isSameAs(failure);
    }
}
