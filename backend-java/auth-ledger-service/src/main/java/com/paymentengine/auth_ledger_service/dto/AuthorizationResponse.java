package com.paymentengine.auth_ledger_service.dto;

import java.util.UUID;
import java.time.Instant;

public record AuthorizationResponse(
        UUID authId,
        String status,
        Long amount,
        String currency,
        UUID correlationId,
        Instant createdAt
) {
}
