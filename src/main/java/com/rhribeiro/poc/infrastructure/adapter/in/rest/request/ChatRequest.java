package com.rhribeiro.poc.infrastructure.adapter.in.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "message must not be blank")
        @Size(max = 16000, message = "message must have at most 16000 characters")
        String message,
        @Size(max = 8000, message = "context must have at most 8000 characters")
        String context) {
}
