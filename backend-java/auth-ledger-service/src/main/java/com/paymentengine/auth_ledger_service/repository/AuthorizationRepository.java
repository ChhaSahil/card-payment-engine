package com.paymentengine.auth_ledger_service.repository;

import com.paymentengine.auth_ledger_service.entity.Authorization;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;

public interface AuthorizationRepository extends JpaRepository<Authorization, UUID> {
    Optional<Authorization> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("Select a from Authorization a where a.authId = :authId")
    Optional<Authorization> findByIdForUpdate(@Param("authId") UUID authId);
}