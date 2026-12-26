package com.paymentengine.auth_ledger_service.entity;

import lombok.*;
import jakarta.persistence.*;
import java.util.UUID;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "authorizations")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Authorization {

    @Id
    @Column(name = "auth_id")
    private UUID authId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "card_id", nullable = false)
    private UUID cardId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, columnDefinition = "CHAR(3)")
    private String currency;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "merchant_id", nullable = false)
    private UUID merchantId;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "status", nullable = false, length = 20)
    private String status; // PENDING, CAPTURED, VOIDED, DECLINED, EXPIRED

    @Column(name = "fraud_score", nullable = false)
    private Integer fraudScore;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
