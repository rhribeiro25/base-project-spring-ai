package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;

class AssistantCapabilitiesServiceTest {
    private final AssistantCapabilitiesService service = new AssistantCapabilitiesService(
            Clock.fixed(Instant.parse("2026-12-15T00:30:00Z"), ZoneOffset.UTC));

    @Test
    void calculatesBoundedExactArithmetic() {
        assertThat(service.calculate(
                        new BigDecimal("12.5"), ArithmeticOperation.MULTIPLY, new BigDecimal("4")))
                .isEqualByComparingTo("50");
        assertThat(service.calculate(BigDecimal.ONE, ArithmeticOperation.DIVIDE, new BigDecimal("3")))
                .isEqualByComparingTo("0.3333333333333333333333333333333333");
    }

    @Test
    void rejectsDivisionByZeroWithActionableMessage() {
        assertThatThrownBy(() -> service.calculate(BigDecimal.ONE, ArithmeticOperation.DIVIDE, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("right must not be zero when operation is DIVIDE");
    }

    @Test
    void rejectsOversizedOperandsWithActionableMessage() {
        assertThatThrownBy(() -> service.calculate(
                        new BigDecimal("1".repeat(101)), ArithmeticOperation.ADD, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 100 significant digits");
    }

    @Test
    void returnsDateInRequestedZone() {
        assertThat(service.currentDate("America/Los_Angeles")).hasToString("2026-12-14");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "Not/A_Real_Zone"})
    void rejectsInvalidZoneWithoutEchoingInput(String zoneId) {
        assertThatThrownBy(() -> service.currentDate(zoneId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("IANA time-zone identifier")
                .hasMessageNotContaining("Not/A_Real_Zone");
    }
}
