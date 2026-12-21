package com.rhribeiro.poc.application.port.in;

import com.rhribeiro.poc.domain.model.ArithmeticOperation;
import java.math.BigDecimal;
import java.time.LocalDate;

public interface AssistantCapabilitiesUseCase {
    BigDecimal calculate(BigDecimal left, ArithmeticOperation operation, BigDecimal right);

    LocalDate currentDate(String zoneId);
}
