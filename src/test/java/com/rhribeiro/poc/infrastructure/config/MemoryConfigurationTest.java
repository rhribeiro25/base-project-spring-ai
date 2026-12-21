package com.rhribeiro.poc.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import static org.assertj.core.api.Assertions.*;

class MemoryConfigurationTest {
    private final MemoryConfiguration configuration = new MemoryConfiguration();

    @Test
    void configuresBoundedMessageWindow() {
        var memory = configuration.chatMemory(new InMemoryChatMemoryRepository(), 4);

        memory.add("conversation", new UserMessage("first question"));
        memory.add("conversation", new AssistantMessage("first answer"));
        memory.add("conversation", new UserMessage("second question"));
        memory.add("conversation", new AssistantMessage("second answer"));
        memory.add("conversation", new UserMessage("third question"));
        memory.add("conversation", new AssistantMessage("third answer"));

        assertThat(memory.get("conversation"))
                .extracting(message -> message.getText())
                .containsExactly("second question", "second answer", "third question", "third answer");
    }

    @Test
    void rejectsUnsafeWindowSize() {
        var repository = new InMemoryChatMemoryRepository();

        assertThatThrownBy(() -> configuration.chatMemory(repository, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Chat memory max messages must be between 2 and 100");
        assertThatThrownBy(() -> configuration.chatMemory(repository, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Chat memory max messages must be between 2 and 100");
    }
}
