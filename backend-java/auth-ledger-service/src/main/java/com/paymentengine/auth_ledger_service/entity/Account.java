package com.paymentengine.auth_ledger_service.entity;

import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;
import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "accounts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Account{

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "account_type", nullable = false, length = 20)
    private String account_type;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, columnDefinition = "CHAR(3)")
    private String currency;

    @Column(name = "available_balance",nullable = false)
    private Long available_balance;

    @Column(name = "held_balance", nullable = false)
    private Long held_balance;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant created_at;
}
