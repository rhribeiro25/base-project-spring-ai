package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.Message;
import com.rhribeiro.poc.domain.model.StructuredAiResponse;

public interface AskStructuredAiUseCase {
    StructuredAiResponse askStructured(Message message);
}
