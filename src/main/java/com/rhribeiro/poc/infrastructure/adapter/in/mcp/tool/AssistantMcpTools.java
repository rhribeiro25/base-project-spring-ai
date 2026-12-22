package com.rhribeiro.poc.infrastructure.adapter.in.mcp.tool;

import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.error.McpToolErrorMapper;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.error.McpToolInputException;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AssistantMcpTools {
    private final AssistantCapabilitiesUseCase capabilities;
    private final McpToolErrorMapper errorMapper;

    public AssistantMcpTools(AssistantCapabilitiesUseCase capabilities, McpToolErrorMapper errorMapper) {
        this.capabilities = Objects.requireNonNull(capabilities);
        this.errorMapper = Objects.requireNonNull(errorMapper);
    }

    public CallToolResult calculateArithmetic(McpTransportContext context, CallToolRequest request) {
        return errorMapper.execute("calculate_arithmetic", context, () -> {
            requireOnlyArguments(request, Set.of("left", "operation", "right"));
            BigDecimal left = decimalArgument(request, "left");
            ArithmeticOperation operation = operationArgument(request);
            BigDecimal right = decimalArgument(request, "right");
            BigDecimal value = capabilities.calculate(left, operation, right);
            return Map.of("value", value.stripTrailingZeros().toPlainString());
        });
    }

    public CallToolResult getCurrentDate(McpTransportContext context, CallToolRequest request) {
        return errorMapper.execute("get_current_date", context, () -> {
            requireOnlyArguments(request, Set.of("zoneId"));
            String zoneId = stringArgument(request, "zoneId");
            var date = capabilities.currentDate(zoneId);
            String normalizedZone = ZoneId.of(zoneId.strip()).getId();
            return Map.of("zoneId", normalizedZone, "date", date.toString());
        });
    }

    private static BigDecimal decimalArgument(CallToolRequest request, String name) {
        Object value = requiredArgument(request, name);
        if (!(value instanceof Number)) {
            throw McpToolInputException.forParameter(name, "must be a JSON number");
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            throw McpToolInputException.forParameter(name, "must be a finite decimal number");
        }
    }

    private static ArithmeticOperation operationArgument(CallToolRequest request) {
        String value = stringArgument(request, "operation");
        try {
            return ArithmeticOperation.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw McpToolInputException.forParameter(
                    "operation", "must be one of ADD, SUBTRACT, MULTIPLY, or DIVIDE");
        }
    }

    private static String stringArgument(CallToolRequest request, String name) {
        Object value = requiredArgument(request, name);
        if (!(value instanceof String text) || text.isBlank()) {
            throw McpToolInputException.forParameter(name, "must be a non-blank JSON string");
        }
        return text;
    }

    private static Object requiredArgument(CallToolRequest request, String name) {
        if (request == null || request.arguments() == null || !request.arguments().containsKey(name)) {
            throw McpToolInputException.forParameter(name, "is required");
        }
        Object value = request.arguments().get(name);
        if (value == null) {
            throw McpToolInputException.forParameter(name, "must not be null");
        }
        return value;
    }

    private static void requireOnlyArguments(CallToolRequest request, Set<String> allowed) {
        if (request == null || request.arguments() == null) {
            return;
        }
        request.arguments().keySet().stream()
                .filter(name -> !allowed.contains(name))
                .findFirst()
                .ifPresent(name -> {
                    throw McpToolInputException.forParameter(name, "is not supported by this tool");
                });
    }
}
