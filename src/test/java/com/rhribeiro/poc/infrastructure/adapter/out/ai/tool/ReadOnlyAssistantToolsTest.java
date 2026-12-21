package com.rhribeiro.poc.infrastructure.adapter.out.ai.tool;

import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import com.rhribeiro.poc.application.service.AssistantCapabilitiesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ReadOnlyAssistantToolsTest {
    private final ReadOnlyAssistantTools tools = new ReadOnlyAssistantTools(new AssistantCapabilitiesService(
            Clock.fixed(Instant.parse("2026-12-15T00:30:00Z"), ZoneOffset.UTC)));

    @Test
    void calculatesExactArithmetic() {
        assertThat(tools.calculate(new BigDecimal("12.5"), ArithmeticOperation.MULTIPLY, new BigDecimal("4")))
                .isEqualTo("Calculation result: 50");
    }

    @Test
    void calculatesNonTerminatingDivisionWithBoundedPrecision() {
        assertThat(tools.calculate(BigDecimal.ONE, ArithmeticOperation.DIVIDE, new BigDecimal("3")))
                .isEqualTo("Calculation result: 0.3333333333333333333333333333333333");
    }

    @Test
    void rejectsDivisionByZeroWithoutThrowingProviderFacingException() {
        assertThat(tools.calculate(BigDecimal.ONE, ArithmeticOperation.DIVIDE, BigDecimal.ZERO))
                .isEqualTo("Calculation rejected: division by zero is not allowed.");
    }

    @Test
    void reportsMissingOperandBeforeDivisionByZero() {
        assertThat(tools.calculate(null, ArithmeticOperation.DIVIDE, BigDecimal.ZERO))
                .isEqualTo("Calculation rejected: operands and operation are required, "
                        + "with at most 100 significant digits.");
    }

    @Test
    void rejectsUnboundedOperands() {
        var oversized = new BigDecimal("1".repeat(101));

        assertThat(tools.calculate(oversized, ArithmeticOperation.ADD, BigDecimal.ONE))
                .isEqualTo("Calculation rejected: operands and operation are required, "
                        + "with at most 100 significant digits.");
    }

    @Test
    void returnsCurrentDateInRequestedTimeZone() {
        assertThat(tools.currentDate("America/Los_Angeles"))
                .isEqualTo("Current date in America/Los_Angeles: 2026-12-14");
    }

    @Test
    void rejectsUnknownTimeZoneWithoutEchoingInput() {
        assertThat(tools.currentDate("Not/A_Real_Zone"))
                .isEqualTo("Date lookup rejected: unknown IANA time zone.");
    }
}
