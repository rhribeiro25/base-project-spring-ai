package com.rhribeiro.poc.infrastructure.adapter.in.mcp.error;

import com.rhribeiro.poc.application.exception.AssistantCapabilityException;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport.McpTraceIdResolver;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.util.JsonHelper;
import org.springframework.stereotype.Component;

@Component
public class McpToolErrorMapper {
    private static final Logger LOGGER = LoggerFactory.getLogger(McpToolErrorMapper.class);
    private static final JsonHelper JSON = new JsonHelper();
    private static final String INTERNAL_MESSAGE =
            "The tool could not complete because of an internal error. Retry later and report the traceId if it persists.";

    private final McpTraceIdResolver traceIds;

    public McpToolErrorMapper(McpTraceIdResolver traceIds) {
        this.traceIds = Objects.requireNonNull(traceIds);
    }

    public CallToolResult execute(
            String toolName, McpTransportContext context, Supplier<Map<String, Object>> operation) {
        String traceId = traceIds.from(context);
        try {
            Map<String, Object> output = operation.get();
            LOGGER.atInfo()
                    .addKeyValue("event", "mcp.tool.succeeded")
                    .addKeyValue("tool", toolName)
                    .addKeyValue("traceId", traceId)
                    .log("MCP tool completed");
            return CallToolResult.builder()
                    .addTextContent(JSON.toJson(output))
                    .structuredContent(output)
                    .isError(false)
                    .meta(Map.of("traceId", traceId))
                    .build();
        } catch (McpToolInputException exception) {
            return expectedFailure(toolName, traceId, McpToolErrorCode.MCP_INVALID_PARAMETER, exception.getMessage());
        } catch (AssistantCapabilityException exception) {
            return expectedFailure(toolName, traceId, businessCode(exception.reason()), exception.getMessage());
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "mcp.tool.failed")
                    .addKeyValue("tool", toolName)
                    .addKeyValue("code", McpToolErrorCode.MCP_INTERNAL_ERROR)
                    .addKeyValue("traceId", traceId)
                    .addKeyValue("retryable", true)
                    .setCause(exception)
                    .log("Unexpected MCP tool failure");
            return failure(McpToolErrorCode.MCP_INTERNAL_ERROR, INTERNAL_MESSAGE, traceId, true);
        }
    }

    private CallToolResult expectedFailure(
            String toolName, String traceId, McpToolErrorCode code, String message) {
        LOGGER.atWarn()
                .addKeyValue("event", "mcp.tool.rejected")
                .addKeyValue("tool", toolName)
                .addKeyValue("code", code)
                .addKeyValue("traceId", traceId)
                .addKeyValue("retryable", false)
                .log("MCP tool request rejected");
        return failure(code, message, traceId, false);
    }

    private static CallToolResult failure(
            McpToolErrorCode code, String message, String traceId, boolean retryable) {
        var error = new McpToolFailure(code.name(), message, traceId, retryable);
        return CallToolResult.builder()
                .addTextContent(JSON.toJson(error))
                .isError(true)
                .meta(Map.of("error", error, "traceId", traceId))
                .build();
    }

    private static McpToolErrorCode businessCode(AssistantCapabilityException.Reason reason) {
        return switch (reason) {
            case DIVISION_BY_ZERO -> McpToolErrorCode.CAPABILITY_DIVISION_BY_ZERO;
            case INVALID_CALCULATION_ARGUMENTS -> McpToolErrorCode.CAPABILITY_INVALID_ARGUMENTS;
            case INVALID_ZONE_FORMAT, UNKNOWN_ZONE -> McpToolErrorCode.CAPABILITY_INVALID_ZONE;
        };
    }

}
