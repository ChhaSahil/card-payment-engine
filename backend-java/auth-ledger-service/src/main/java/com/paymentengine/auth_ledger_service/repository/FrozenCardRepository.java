package com.paymentengine.auth_ledger_service.repository;

import com.paymentengine.auth_ledger_service.entity.FrozenCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FrozenCardRepository extends JpaRepository<FrozenCard, UUID> {
}
