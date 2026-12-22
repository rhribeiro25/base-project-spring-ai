package com.rhribeiro.poc.infrastructure.adapter.in.mcp.error;

public record McpToolFailure(String code, String message, String traceId, boolean retryable) {}
