package com.rhribeiro.poc.application.port.out;

import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;

public interface StructuredChatModelPort {
    StructuredAiResponse generateStructured(Message message);
}
