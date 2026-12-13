package com.rhribeiro.poc.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class MessageTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n\t"})
    void rejectsEmptyMessages(String content) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Message(content));
    }

    @Test
    void normalizesMissingContext() {
        assertThat(new Message("Hello", null).context()).isEmpty();
        assertThat(new Message("Hello", "  customer tier: premium  ").context())
                .isEqualTo("customer tier: premium");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsEmptyResponses(String content) {
        assertThatIllegalArgumentException().isThrownBy(() -> new AiResponse(content));
    }
}
