package com.rhribeiro.poc.application.exception;

import java.util.Objects;

public class AssistantCapabilityException extends IllegalArgumentException {
    private final Reason reason;

    public AssistantCapabilityException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason);
    }

    public Reason reason() {
        return reason;
    }

    public enum Reason {
        INVALID_CALCULATION_ARGUMENTS,
        DIVISION_BY_ZERO,
        INVALID_ZONE_FORMAT,
        UNKNOWN_ZONE
    }
}
