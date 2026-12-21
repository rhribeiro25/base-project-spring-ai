package com.rhribeiro.poc.domain.model;

import java.util.regex.Pattern;

public record ConversationId(String value) {
    private static final int MAX_LENGTH = 100;
    private static final Pattern VALID_VALUE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:-]*");

    public ConversationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Conversation id cannot be empty");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH || !VALID_VALUE.matcher(value).matches()) {
            throw new IllegalArgumentException("Conversation id has an invalid format");
        }
    }
}
