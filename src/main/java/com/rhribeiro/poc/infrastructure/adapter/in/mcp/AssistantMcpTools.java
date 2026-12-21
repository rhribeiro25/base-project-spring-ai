package com.rhribeiro.poc.infrastructure.adapter.in.mcp;

import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Objects;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class AssistantMcpTools {
    private final AssistantCapabilitiesUseCase capabilities;

    public AssistantMcpTools(AssistantCapabilitiesUseCase capabilities) {
        this.capabilities = Objects.requireNonNull(capabilities);
    }

    @McpTool(
            name = "calculate_arithmetic",
            description = "Calculate exact decimal arithmetic. Use when a request requires addition, subtraction, "
                    + "multiplication, or division rather than an estimated answer. Operands are limited to 100 "
                    + "significant digits and division by zero is rejected.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public CalculationResult calculateArithmetic(
            @McpToolParam(
                    description = "First decimal operand with at most 100 significant digits, for example 12.5",
                    required = true)
                    BigDecimal left,
            @McpToolParam(
                    description = "Operation to perform: ADD, SUBTRACT, MULTIPLY, or DIVIDE",
                    required = true)
                    ArithmeticOperation operation,
            @McpToolParam(
                    description = "Second decimal operand with at most 100 significant digits, for example 4",
                    required = true)
                    BigDecimal right) {
        BigDecimal value = capabilities.calculate(left, operation, right);
        return new CalculationResult(value.stripTrailingZeros().toPlainString());
    }

    @McpTool(
            name = "get_current_date",
            description = "Get the current calendar date in one IANA time zone. Use for questions asking what date "
                    + "it is today in a specific region; do not use it for time, forecasts, or date arithmetic.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false))
    public CurrentDateResult getCurrentDate(
            @McpToolParam(
                    description = "IANA time-zone identifier up to 64 characters, for example Europe/Dublin",
                    required = true)
                    String zoneId) {
        var date = capabilities.currentDate(zoneId);
        String normalizedZone = ZoneId.of(zoneId.strip()).getId();
        return new CurrentDateResult(normalizedZone, date.toString());
    }

    public record CalculationResult(String value) {}

    public record CurrentDateResult(String zoneId, String date) {}
}
