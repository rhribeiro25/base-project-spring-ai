package com.rhribeiro.poc.infrastructure.adapter.out.ai.tool;

import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.application.exception.AssistantCapabilityException;
import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Objects;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class ReadOnlyAssistantTools {
    private final AssistantCapabilitiesUseCase capabilities;

    public ReadOnlyAssistantTools(AssistantCapabilitiesUseCase capabilities) {
        this.capabilities = Objects.requireNonNull(capabilities);
    }

    @Tool(name = "calculate", description = "Use this read-only tool when exact arithmetic is required. "
            + "It supports addition, subtraction, multiplication, and division of decimal numbers.")
    public String calculate(
            @ToolParam(description = "First decimal operand, with at most 100 significant digits") BigDecimal left,
            @ToolParam(description = "Arithmetic operation: ADD, SUBTRACT, MULTIPLY, or DIVIDE")
                    ArithmeticOperation operation,
            @ToolParam(description = "Second decimal operand, with at most 100 significant digits") BigDecimal right) {
        try {
            BigDecimal result = capabilities.calculate(left, operation, right);
            return "Calculation result: " + result.stripTrailingZeros().toPlainString();
        } catch (AssistantCapabilityException exception) {
            if (exception.reason() == AssistantCapabilityException.Reason.DIVISION_BY_ZERO) {
                return "Calculation rejected: division by zero is not allowed.";
            }
            return "Calculation rejected: operands and operation are required, with at most 100 significant digits.";
        }
    }

    @Tool(name = "currentDate", description = "Use this read-only tool when the current calendar date is required "
            + "for a specific IANA time zone, such as Europe/Dublin or America/Sao_Paulo.")
    public String currentDate(
            @ToolParam(description = "IANA time-zone identifier, for example Europe/Dublin") String zoneId) {
        try {
            var date = capabilities.currentDate(zoneId);
            ZoneId zone = ZoneId.of(zoneId.strip());
            return "Current date in " + zone + ": " + date;
        } catch (AssistantCapabilityException exception) {
            if (exception.reason() == AssistantCapabilityException.Reason.INVALID_ZONE_FORMAT) {
                return "Date lookup rejected: provide an IANA time-zone identifier up to 64 characters.";
            }
            return "Date lookup rejected: unknown IANA time zone.";
        }
    }
}
