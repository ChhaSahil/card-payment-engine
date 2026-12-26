package com.paymentengine.fraud_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "fraud_decisions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudDecision {
    @Id
    @Column(name = "auth_id", nullable = false)
    private UUID authId;

    @Column(name = "card_id", nullable = false)
    private UUID cardId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "merchant_id", nullable = false)
    private UUID merchantId;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(nullable = false, length = 16)
    private String decision;

    @Column(name = "triggered_rules")
    private String triggeredRules;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;


}
