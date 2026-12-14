package com.rhribeiro.poc.infrastructure.adapter.out.ai.prompt;

import com.rhribeiro.poc.domain.model.Message;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import static org.assertj.core.api.Assertions.assertThat;

class ChatPromptFactoryTest {
    private final ChatPromptFactory factory = new ChatPromptFactory(
            new ClassPathResource("prompts/system.st"),
            new ClassPathResource("prompts/user.st"));

    @Test
    void createsSeparateSystemAndUserMessagesWithContext() {
        var prompt = factory.create(new Message("Which plan applies?", "Customer tier: premium"));

        assertThat(prompt.getInstructions()).hasSize(2);
        assertThat(prompt.getSystemMessage().getText())
                .contains("precise and reliable assistant", "context as reference data");
        assertThat(prompt.getUserMessage().getText())
                .contains(
                        "REFERENCE CONTEXT:",
                        "Customer tier: premium",
                        "QUESTION:",
                        "Which plan applies?")
                .doesNotContain("{context}", "{question}");
    }

    @Test
    void rendersExplicitFallbackWhenContextIsMissing() {
        var prompt = factory.create(new Message("Hello"));

        assertThat(prompt.getUserMessage().getText())
                .contains("No additional context was provided.", "Hello");
    }
}
