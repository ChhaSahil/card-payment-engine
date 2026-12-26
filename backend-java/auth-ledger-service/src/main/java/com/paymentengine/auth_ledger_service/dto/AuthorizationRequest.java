package com.paymentengine.auth_ledger_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record AuthorizationRequest(
        @NotNull UUID cardId,
        @NotNull UUID accountId,
        @NotNull UUID merchantId,
        @NotNull @Positive Long amount,
        @NotBlank String currency
) {
}
