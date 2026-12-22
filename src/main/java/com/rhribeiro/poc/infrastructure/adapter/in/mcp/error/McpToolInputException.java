package com.rhribeiro.poc.infrastructure.adapter.in.mcp.error;

public final class McpToolInputException extends IllegalArgumentException {
    private McpToolInputException(String message) {
        super(message);
    }

    public static McpToolInputException forParameter(String parameter, String requirement) {
        return new McpToolInputException("Parameter '%s' %s".formatted(parameter, requirement));
    }
}
