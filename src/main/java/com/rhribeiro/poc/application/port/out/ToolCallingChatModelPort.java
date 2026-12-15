package com.rhribeiro.poc.application.port.out;

import com.rhribeiro.poc.domain.model.AiResponse;
import com.rhribeiro.poc.domain.model.Message;

public interface ToolCallingChatModelPort {
    AiResponse generateWithTools(Message message);
}
