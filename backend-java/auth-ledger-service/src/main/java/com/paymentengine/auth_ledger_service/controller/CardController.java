package com.paymentengine.auth_ledger_service.controller;

import com.paymentengine.auth_ledger_service.entity.FrozenCard;
import com.paymentengine.auth_ledger_service.repository.FrozenCardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/cards")
@RequiredArgsConstructor
public class CardController {
    private final FrozenCardRepository frozenCardRepository;

    @PostMapping("/{cardId}/freeze")
    public ResponseEntity freezeCard(@PathVariable UUID cardId, @RequestBody(required = false) Map<String,String> body){
        String reason = (body!=null && body.get("reason")!=null)?body.get("reason"):"Frozen by AI Fraud Investigator";
        FrozenCard saved = frozenCardRepository.save(new FrozenCard(cardId,reason));

        return ResponseEntity.ok(Map.of(
                "cardId", saved.getCardId(),
                "status", "FROZEN",
                "reason", saved.getReason(),
                "frozenAt", saved.getFrozenAt()
        ));
    }

    @DeleteMapping("/{cardId}/freeze")
    public ResponseEntity unfreezeCard(@PathVariable UUID cardId){
        boolean wasFrozen = frozenCardRepository.existsById(cardId);
        if(wasFrozen){
            frozenCardRepository.deleteById(cardId);
        }
        return ResponseEntity.ok(Map.of(
                "cardId", cardId,
                "status", "ACTIVE",
                "wasFrozen", wasFrozen,
                "unFrozenAt", Instant.now()
        ));
    }
}
