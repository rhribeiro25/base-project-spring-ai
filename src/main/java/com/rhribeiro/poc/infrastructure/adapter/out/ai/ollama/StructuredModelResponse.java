package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

public record StructuredModelResponse(
        @JsonPropertyDescription("A direct, self-contained answer in the same language as the question") String answer,
        @JsonPropertyDescription("Between 1 and 10 concise key points supporting the answer") List<String> keyPoints) {
}
