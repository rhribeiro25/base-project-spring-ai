package com.rhribeiro.poc.infrastructure.adapter.in.rest.error;

import java.time.Instant;
import java.util.List;

public record ApiError(Instant timestamp, int status, String message, List<String> details) {
}
