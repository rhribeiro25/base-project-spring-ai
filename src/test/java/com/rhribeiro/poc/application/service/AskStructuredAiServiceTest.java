package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AskStructuredAiServiceTest {
    @Mock
    private StructuredChatModelPort structuredChatModelPort;

    @Test
    void delegatesToStructuredProviderIndependentPort() {
        var message = new Message("Explain SOLID");
        var response = new StructuredAiResponse("Five design principles", List.of("Single Responsibility"));
        when(structuredChatModelPort.generateStructured(message)).thenReturn(response);

        assertThat(new AskStructuredAiService(structuredChatModelPort).askStructured(message)).isSameAs(response);
        verify(structuredChatModelPort).generateStructured(message);
    }

    @Test
    void propagatesProviderFailure() {
        var message = new Message("Explain SOLID");
        var failure = new AiProviderException("Unavailable", new RuntimeException());
        when(structuredChatModelPort.generateStructured(message)).thenThrow(failure);

        assertThatThrownBy(() -> new AskStructuredAiService(structuredChatModelPort).askStructured(message))
                .isSameAs(failure);
    }
}
