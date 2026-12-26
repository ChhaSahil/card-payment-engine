package com.paymentengine.auth_ledger_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.*;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;
@Entity
@Table(name="frozen_cards")
public class FrozenCard {

    @Id
    private UUID cardId;

    private String reason;

    private Instant frozenAt = Instant.now();

    protected FrozenCard(){

    }
    public FrozenCard(UUID cardId, String reason){
        this.cardId = cardId;
        this.reason = reason;
        this.frozenAt = Instant.now();
    }

    public UUID getCardId(){return cardId;}
    public String getReason(){return reason;}
    public Instant getFrozenAt(){return frozenAt;}


}
