package com.rhribeiro.poc.domain.model;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class StructuredAiResponseTest {
    @Test
    void normalizesAnswerAndKeyPointsAndKeepsAnImmutableCopy() {
        var source = new ArrayList<>(List.of("  First point  ", "Second point"));

        var response = new StructuredAiResponse("  Direct answer  ", source);
        source.add("Changed later");

        assertThat(response.answer()).isEqualTo("Direct answer");
        assertThat(response.keyPoints()).containsExactly("First point", "Second point");
        assertThatThrownBy(() -> response.keyPoints().add("Not allowed"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsBlankAnswer() {
        assertThatThrownBy(() -> new StructuredAiResponse(" ", List.of("Point")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Structured AI response answer cannot be empty");
    }

    @Test
    void rejectsMissingKeyPoints() {
        assertThatThrownBy(() -> new StructuredAiResponse("Answer", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Structured AI response must contain between 1 and 10 key points");
    }

    @Test
    void rejectsBlankKeyPoint() {
        assertThatThrownBy(() -> new StructuredAiResponse("Answer", List.of(" ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Structured AI response key points cannot be empty");
    }

    @Test
    void rejectsMoreThanTenKeyPoints() {
        assertThatThrownBy(() -> new StructuredAiResponse("Answer", List.of(
                "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Structured AI response must contain between 1 and 10 key points");
    }
}
