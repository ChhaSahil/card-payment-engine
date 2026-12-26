package com.paymentengine.fraud_service.dto;

import java.util.UUID;
import java.util.List;
import java.time.Instant;

public record FraudEvaluatedEvent(
        UUID authId,
        UUID accountId,
        UUID merchantId,
        UUID cardId,
        Long amount,
        String currency,
        int riskScore,
        String decision,
        List<String> triggeredRules,
        Instant evaluatedAt

) {
}
