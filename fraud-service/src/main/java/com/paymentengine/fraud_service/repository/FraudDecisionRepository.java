package com.paymentengine.fraud_service.repository;

import com.paymentengine.fraud_service.entity.FraudDecision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FraudDecisionRepository extends JpaRepository<FraudDecision, UUID> {
    List<FraudDecision> findTop20ByCardIdOrderByEvaluatedAtDesc(UUID cardId);

}
