package com.rhribeiro.poc.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;

class ConversationIdTest {
    @Test
    void normalizesValidIdentifier() {
        assertThat(new ConversationId(" session-42 ").value()).isEqualTo("session-42");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "-starts-with-symbol", "contains space", "contains/slash", "contains?query"})
    void rejectsInvalidIdentifier(String value) {
        assertThatThrownBy(() -> new ConversationId(value))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsIdentifierLongerThanContractLimit() {
        assertThatThrownBy(() -> new ConversationId("a".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Conversation id has an invalid format");
    }
}
