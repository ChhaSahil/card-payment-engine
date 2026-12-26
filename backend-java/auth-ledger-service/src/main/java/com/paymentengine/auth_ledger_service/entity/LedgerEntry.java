package com.paymentengine.auth_ledger_service.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ledger_entries")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LedgerEntry {

    @Id
    @Column(name = "entry_id")
    private UUID entryId;

    @Column(name = "journal_id", nullable = false)
    private UUID journalId;

    @Column(name = "auth_id", nullable = false)
    private UUID authId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "direction", nullable = false, length = 6)
    private String direction; // DEBIT or CREDIT

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}