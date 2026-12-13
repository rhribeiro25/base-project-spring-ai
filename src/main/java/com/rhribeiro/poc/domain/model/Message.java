package com.rhribeiro.poc.domain.model;

public record Message(String content, String context) {
    public Message(String content) {
        this(content, "");
    }

    public Message {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message content cannot be empty");
        }
        context = context == null ? "" : context.strip();
    }
}
