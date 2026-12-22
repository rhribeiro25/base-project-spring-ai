package com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport;

import io.modelcontextprotocol.common.McpTransportContext;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class McpTraceIdResolver {
    public static final String HEADER = "X-Trace-Id";
    public static final String CONTEXT_KEY = "traceId";
    public static final String REQUEST_ATTRIBUTE = McpTraceIdResolver.class.getName() + ".traceId";

    private static final Pattern SAFE_TRACE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    public String resolve(String candidate) {
        if (candidate != null && SAFE_TRACE_ID.matcher(candidate).matches()) {
            return candidate;
        }
        return UUID.randomUUID().toString();
    }

    public String from(McpTransportContext context) {
        Object candidate = context == null ? null : context.get(CONTEXT_KEY);
        return resolve(candidate instanceof String value ? value : null);
    }
}
