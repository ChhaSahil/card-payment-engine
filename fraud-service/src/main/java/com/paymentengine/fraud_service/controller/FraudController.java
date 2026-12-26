package com.paymentengine.fraud_service.controller;

import com.paymentengine.fraud_service.repository.FraudDecisionRepository;
import com.paymentengine.fraud_service.entity.FraudDecision;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fraud")
@RequiredArgsConstructor
public class FraudController {

    private final FraudDecisionRepository fraudDecisionRepository;

    @GetMapping("/{authId}")
    public FraudDecision getDecision(@PathVariable UUID authId) {
        return fraudDecisionRepository.findById(authId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fraud decision not found for authId: " + authId));
    }

    @GetMapping("/cards/{cardId}")
    public List<FraudDecision> getCardHistory(@PathVariable UUID cardId) {
        return fraudDecisionRepository.findTop20ByCardIdOrderByEvaluatedAtDesc(cardId);
    }
}
