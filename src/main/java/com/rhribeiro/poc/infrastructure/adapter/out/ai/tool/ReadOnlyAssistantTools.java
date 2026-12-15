package com.rhribeiro.poc.infrastructure.adapter.out.ai.tool;

import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class ReadOnlyAssistantTools {
    private static final int MAX_NUMBER_PRECISION = 100;
    private static final int MAX_ZONE_ID_LENGTH = 64;

    private final Clock clock;

    public ReadOnlyAssistantTools(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    @Tool(name = "calculate", description = "Use this read-only tool when exact arithmetic is required. "
            + "It supports addition, subtraction, multiplication, and division of decimal numbers.")
    public String calculate(
            @ToolParam(description = "First decimal operand, with at most 100 significant digits") BigDecimal left,
            @ToolParam(description = "Arithmetic operation: ADD, SUBTRACT, MULTIPLY, or DIVIDE")
                    ArithmeticOperation operation,
            @ToolParam(description = "Second decimal operand, with at most 100 significant digits") BigDecimal right) {
        if (!isSupportedNumber(left) || !isSupportedNumber(right) || operation == null) {
            return "Calculation rejected: operands and operation are required, with at most 100 significant digits.";
        }
        if (operation == ArithmeticOperation.DIVIDE && right.signum() == 0) {
            return "Calculation rejected: division by zero is not allowed.";
        }

        BigDecimal result = switch (operation) {
            case ADD -> left.add(right);
            case SUBTRACT -> left.subtract(right);
            case MULTIPLY -> left.multiply(right);
            case DIVIDE -> left.divide(right, MathContext.DECIMAL128);
        };
        return "Calculation result: " + result.stripTrailingZeros().toPlainString();
    }

    @Tool(name = "currentDate", description = "Use this read-only tool when the current calendar date is required "
            + "for a specific IANA time zone, such as Europe/Dublin or America/Sao_Paulo.")
    public String currentDate(
            @ToolParam(description = "IANA time-zone identifier, for example Europe/Dublin") String zoneId) {
        if (zoneId == null || zoneId.isBlank() || zoneId.length() > MAX_ZONE_ID_LENGTH) {
            return "Date lookup rejected: provide an IANA time-zone identifier up to 64 characters.";
        }
        try {
            ZoneId zone = ZoneId.of(zoneId.strip());
            return "Current date in " + zone + ": " + LocalDate.now(clock.withZone(zone));
        } catch (DateTimeException exception) {
            return "Date lookup rejected: unknown IANA time zone.";
        }
    }

    private static boolean isSupportedNumber(BigDecimal value) {
        return value != null && value.precision() <= MAX_NUMBER_PRECISION;
    }
}
