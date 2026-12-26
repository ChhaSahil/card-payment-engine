package com.paymentengine.auth_ledger_service.repository;

import com.paymentengine.auth_ledger_service.entity.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {
    List<LedgerEntry> findByAuthId(UUID authId);
}
