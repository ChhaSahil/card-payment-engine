package com.paymentengine.fraud_service.dto;
import java.util.UUID;

public record PaymentEvent(
        UUID authId,
        UUID cardId,
        UUID accountId,
        UUID merchantId,
        Long amount,
        String currency,
        String status,
        UUID correlationId

) {
}
