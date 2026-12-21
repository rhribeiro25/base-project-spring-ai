package com.rhribeiro.poc.infrastructure.adapter.in.mcp;

import com.rhribeiro.poc.application.service.AssistantCapabilitiesService;
import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AssistantMcpToolsTest {
    private final AssistantMcpTools tools = new AssistantMcpTools(new AssistantCapabilitiesService(
            Clock.fixed(Instant.parse("2026-12-15T00:30:00Z"), ZoneOffset.UTC)));

    @Test
    void returnsCompactStructuredCalculationResult() {
        assertThat(tools.calculateArithmetic(
                        new BigDecimal("12.5"), ArithmeticOperation.MULTIPLY, new BigDecimal("4")))
                .isEqualTo(new AssistantMcpTools.CalculationResult("50"));
    }

    @Test
    void returnsCompactStructuredDateResult() {
        assertThat(tools.getCurrentDate("America/Los_Angeles"))
                .isEqualTo(new AssistantMcpTools.CurrentDateResult("America/Los_Angeles", "2026-12-14"));
    }

    @Test
    void preservesModelReadableSemanticErrors() {
        assertThatThrownBy(() -> tools.calculateArithmetic(
                        BigDecimal.ONE, ArithmeticOperation.DIVIDE, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("right must not be zero when operation is DIVIDE");
    }
}
