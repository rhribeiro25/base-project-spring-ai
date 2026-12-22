package com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class McpHttpTraceFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(McpHttpTraceFilter.class);

    private final McpTraceIdResolver traceIds;
    private final String mcpEndpoint;

    public McpHttpTraceFilter(
            McpTraceIdResolver traceIds, McpServerStreamableHttpProperties transportProperties) {
        this.traceIds = Objects.requireNonNull(traceIds);
        this.mcpEndpoint = Objects.requireNonNull(transportProperties).getMcpEndpoint();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().equals(mcpEndpoint);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = traceIds.resolve(request.getHeader(McpTraceIdResolver.HEADER));
        request.setAttribute(McpTraceIdResolver.REQUEST_ATTRIBUTE, traceId);
        response.setHeader(McpTraceIdResolver.HEADER, traceId);
        long startedAt = System.nanoTime();

        try (MDC.MDCCloseable ignored = MDC.putCloseable(McpTraceIdResolver.CONTEXT_KEY, traceId)) {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
            LOGGER.atInfo()
                    .addKeyValue("event", "mcp.http.completed")
                    .addKeyValue("method", request.getMethod())
                    .addKeyValue("path", request.getRequestURI())
                    .addKeyValue("status", response.getStatus())
                    .addKeyValue("durationMs", durationMs)
                    .addKeyValue("traceId", traceId)
                    .log("MCP HTTP request completed");
        }
    }
}
