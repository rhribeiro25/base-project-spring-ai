package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;

public interface AskAiWithToolsUseCase {
    AiResponse askWithTools(Message message);
}
