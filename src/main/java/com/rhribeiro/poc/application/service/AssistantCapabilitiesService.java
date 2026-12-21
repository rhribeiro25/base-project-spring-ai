package com.rhribeiro.poc.application.service;

import com.rhribeiro.poc.application.exception.AssistantCapabilityException;
import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

public class AssistantCapabilitiesService implements AssistantCapabilitiesUseCase {
    private static final int MAX_NUMBER_PRECISION = 100;
    private static final int MAX_ZONE_ID_LENGTH = 64;

    private final Clock clock;

    public AssistantCapabilitiesService(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public BigDecimal calculate(BigDecimal left, ArithmeticOperation operation, BigDecimal right) {
        if (!isSupportedNumber(left) || !isSupportedNumber(right) || operation == null) {
            throw new AssistantCapabilityException(
                    AssistantCapabilityException.Reason.INVALID_CALCULATION_ARGUMENTS,
                    "left, operation, and right are required; decimal operands must have at most 100 significant digits");
        }
        if (operation == ArithmeticOperation.DIVIDE && right.signum() == 0) {
            throw new AssistantCapabilityException(
                    AssistantCapabilityException.Reason.DIVISION_BY_ZERO,
                    "right must not be zero when operation is DIVIDE");
        }

        return switch (operation) {
            case ADD -> left.add(right);
            case SUBTRACT -> left.subtract(right);
            case MULTIPLY -> left.multiply(right);
            case DIVIDE -> left.divide(right, MathContext.DECIMAL128);
        };
    }

    @Override
    public LocalDate currentDate(String zoneId) {
        if (zoneId == null || zoneId.isBlank() || zoneId.length() > MAX_ZONE_ID_LENGTH) {
            throw new AssistantCapabilityException(
                    AssistantCapabilityException.Reason.INVALID_ZONE_FORMAT,
                    "zoneId must be an IANA time-zone identifier up to 64 characters, for example Europe/Dublin");
        }
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(zoneId.strip())));
        } catch (DateTimeException exception) {
            throw new AssistantCapabilityException(
                    AssistantCapabilityException.Reason.UNKNOWN_ZONE,
                    "zoneId must be a known IANA time-zone identifier, for example Europe/Dublin");
        }
    }

    private static boolean isSupportedNumber(BigDecimal value) {
        return value != null && value.precision() <= MAX_NUMBER_PRECISION;
    }
}
