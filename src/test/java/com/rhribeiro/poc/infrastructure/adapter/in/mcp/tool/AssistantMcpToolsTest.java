package com.rhribeiro.poc.infrastructure.adapter.in.mcp.tool;

import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.application.service.AssistantCapabilitiesService;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.error.McpToolErrorMapper;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.error.McpToolFailure;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport.McpTraceIdResolver;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssistantMcpToolsTest {
    private static final String TRACE_ID = "test-trace-123";
    private static final McpTransportContext CONTEXT =
            McpTransportContext.create(Map.of(McpTraceIdResolver.CONTEXT_KEY, TRACE_ID));

    private final McpTraceIdResolver traceIds = new McpTraceIdResolver();
    private final McpToolErrorMapper errorMapper = new McpToolErrorMapper(traceIds);
    private final AssistantMcpTools tools = new AssistantMcpTools(
            new AssistantCapabilitiesService(
                    Clock.fixed(Instant.parse("2026-12-15T00:30:00Z"), ZoneOffset.UTC)),
            errorMapper);

    @Test
    void returnsCompactStructuredCalculationResult() {
        CallToolResult result = tools.calculateArithmetic(CONTEXT, request(
                "calculate_arithmetic",
                Map.of("left", 12.5, "operation", "MULTIPLY", "right", 4)));

        assertThat(result.isError()).isFalse();
        assertThat(result.structuredContent()).isEqualTo(Map.of("value", "50"));
        assertThat(result.meta()).containsEntry("traceId", TRACE_ID);
    }

    @Test
    void returnsCompactStructuredDateResult() {
        CallToolResult result = tools.getCurrentDate(
                CONTEXT, request("get_current_date", Map.of("zoneId", "America/Los_Angeles")));

        assertThat(result.isError()).isFalse();
        assertThat(result.structuredContent())
                .isEqualTo(Map.of("zoneId", "America/Los_Angeles", "date", "2026-12-14"));
    }

    @Test
    void mapsDivisionByZeroToBusinessToolFailure() {
        CallToolResult result = tools.calculateArithmetic(CONTEXT, request(
                "calculate_arithmetic",
                Map.of("left", 1, "operation", "DIVIDE", "right", 0)));

        assertFailure(
                result,
                "CAPABILITY_DIVISION_BY_ZERO",
                "right must not be zero when operation is DIVIDE",
                false);
    }

    @Test
    void mapsInvalidParameterToToolFailure() {
        CallToolResult result = tools.calculateArithmetic(CONTEXT, request(
                "calculate_arithmetic", Map.of("left", 1, "operation", "ADD")));

        assertFailure(result, "MCP_INVALID_PARAMETER", "Parameter 'right' is required", false);
    }

    @Test
    void sanitizesUnexpectedInternalFailure() {
        AssistantCapabilitiesUseCase failingCapabilities = mock(AssistantCapabilitiesUseCase.class);
        when(failingCapabilities.calculate(any(), any(), any()))
                .thenThrow(new IllegalStateException("database password was exposed"));
        var failingTools = new AssistantMcpTools(failingCapabilities, errorMapper);

        CallToolResult result = failingTools.calculateArithmetic(CONTEXT, request(
                "calculate_arithmetic",
                Map.of("left", 1, "operation", "ADD", "right", 2)));

        assertFailure(
                result,
                "MCP_INTERNAL_ERROR",
                "The tool could not complete because of an internal error.",
                true);
        assertThat(result.content().toString()).doesNotContain("database password");
    }

    private static CallToolRequest request(String tool, Map<String, Object> arguments) {
        return new CallToolRequest(tool, arguments, null);
    }

    private static void assertFailure(
            CallToolResult result, String code, String messageFragment, boolean retryable) {
        assertThat(result.isError()).isTrue();
        assertThat(result.content().toString())
                .contains(code, messageFragment, TRACE_ID)
                .doesNotContain("Exception", "at com.");
        assertThat(result.meta()).containsEntry("traceId", TRACE_ID);
        assertThat(result.meta().get("error"))
                .isInstanceOfSatisfying(McpToolFailure.class, error -> {
                    assertThat(error.code()).isEqualTo(code);
                    assertThat(error.message()).contains(messageFragment);
                    assertThat(error.traceId()).isEqualTo(TRACE_ID);
                    assertThat(error.retryable()).isEqualTo(retryable);
                });
    }
}
