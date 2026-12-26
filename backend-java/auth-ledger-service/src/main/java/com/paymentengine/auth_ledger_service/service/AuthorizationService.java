package com.paymentengine.auth_ledger_service.service;

import com.paymentengine.auth_ledger_service.dto.AuthorizationRequest;
import com.paymentengine.auth_ledger_service.dto.AuthorizationResponse;
import com.paymentengine.auth_ledger_service.entity.Authorization;
import com.paymentengine.auth_ledger_service.entity.Account;
import com.paymentengine.auth_ledger_service.entity.LedgerEntry;
import com.paymentengine.auth_ledger_service.entity.OutboxEvent;
import com.paymentengine.auth_ledger_service.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthorizationService {

    private final OutboxEventRepository outboxEventRepository;
    private final AccountRepository accountRepository;
    private final AuthorizationRepository authorizationRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final FrozenCardRepository frozenCardRepository;

    @Transactional
    public AuthorizationResponse authorize(String idempotencyKey, AuthorizationRequest request) {
        Optional<Authorization> existing = authorizationRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        if (frozenCardRepository.existsById(request.cardId())) {
            // Either throw a 403/422 exception or return a DECLINED authorization
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Card is frozen due to suspected fraud");
        }
        Account carholder = accountRepository.findByIdForUpdate(request.accountId()).orElseThrow(()->new IllegalArgumentException("Cardholder account not found"));

        Instant now = Instant.now();
        UUID authId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        String status;
        String eventType;

        if(carholder.getAvailable_balance()>=request.amount()){
            carholder.setAvailable_balance(carholder.getAvailable_balance()-request.amount());
            carholder.setHeld_balance(carholder.getHeld_balance()+request.amount());
            status = "PENDING";
            eventType = "AUTH_APPROVED";
        }
        else{
            status = "DECLINED";
            eventType = "AUTH_DECLINED";
        }

        Authorization auth = Authorization.builder()
                .authId(authId)
                .idempotencyKey(idempotencyKey)
                .cardId(request.cardId())
                .accountId(request.accountId())
                .merchantId(request.merchantId())
                .amount(request.amount())
                .fraudScore(0)
                .correlationId(correlationId)
                .status(status)
                .currency(request.currency())
                .expiresAt(now.plus(7,ChronoUnit.DAYS))
                .createdAt(now)
                .updatedAt(now)
                .build();
        authorizationRepository.save(auth);
        String payload = """
                {"authId":"%s","cardId":"%s","accountId":"%s","merchantId":"%s","amount":%d,"currency":"%s","status":"%s","correlationId":"%s"}
                """.formatted(authId, request.cardId(), request.accountId(), request.merchantId(),
                request.amount(), request.currency(), status, correlationId).trim();

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .eventId(UUID.randomUUID())
                .eventType(eventType)
                .aggregateType("AUTHORIZATION")
                .aggregateId(request.cardId())
                .payload(payload)
                .published(false)
                .createdAt(now)
                .build();

        outboxEventRepository.save(outboxEvent);

        return toResponse(auth);
    }

    private AuthorizationResponse toResponse(Authorization auth) {
        return new AuthorizationResponse(
                auth.getAuthId(),
                auth.getStatus(),
                auth.getAmount(),
                auth.getCurrency(),
                auth.getCorrelationId(),
                auth.getCreatedAt()
        );
    }

    @Transactional
    public AuthorizationResponse capture(UUID authId) {
        Authorization auth = authorizationRepository.findByIdForUpdate(authId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Authorization id not found"));
        if("CAPTURED".equals(auth.getStatus())){
            return toResponse(auth);
        }
        if(!"PENDING".equals(auth.getStatus())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot capture authorization in status: "+ auth.getStatus());
        }
        UUID firstId = auth.getAccountId().compareTo(auth.getMerchantId()) < 0 ? auth.getAccountId() : auth.getMerchantId();
        UUID secondId = firstId.equals(auth.getAccountId()) ? auth.getMerchantId() : auth.getAccountId();
        Account first = accountRepository.findByIdForUpdate(firstId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        Account second = accountRepository.findByIdForUpdate(secondId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        Account cardholder = first.getAccountId().equals(auth.getAccountId())? first : second;
        Account merchant = first.getAccountId().equals(auth.getMerchantId())? first : second;

        cardholder.setHeld_balance(cardholder.getHeld_balance() - auth.getAmount());
        merchant.setAvailable_balance(merchant.getAvailable_balance() + auth.getAmount());

        accountRepository.saveAll(List.of(cardholder,merchant));

        Instant now = Instant.now();
        UUID journalId = UUID.randomUUID();

        LedgerEntry debit = LedgerEntry.builder()
                .entryId(UUID.randomUUID())
                .journalId(journalId)
                .authId(auth.getAuthId())
                .accountId(cardholder.getAccountId())
                .direction("DEBIT")
                .amount(auth.getAmount())
                .createdAt(now)
                .build();
        LedgerEntry credit = LedgerEntry.builder()
                .entryId(UUID.randomUUID())
                .journalId(journalId)
                .authId(auth.getAuthId())
                .accountId(merchant.getAccountId())
                .direction("CREDIT")
                .amount(auth.getAmount())
                .createdAt(now)
                .build();
        ledgerEntryRepository.save(debit);
        ledgerEntryRepository.save(credit);

        auth.setStatus("CAPTURED");
        auth.setUpdatedAt(now);
        authorizationRepository.save(auth);

        String payload = """
                {"authId":"%s","journalId":"%s","cardId":"%s","accountId":"%s","merchantId":"%s","amount":%d,"currency":"%s","status":"CAPTURED"}
                """.formatted(auth.getAuthId(), journalId, auth.getCardId(), auth.getAccountId(),
                auth.getMerchantId(), auth.getAmount(), auth.getCurrency()).trim();

        outboxEventRepository.save(OutboxEvent.builder()
                .eventId(UUID.randomUUID())
                .aggregateType("AUTHORIZATION")
                .aggregateId(auth.getCardId())
                .eventType("AUTH_CAPTURED")
                .payload(payload)
                .published(false)
                .createdAt(now)
                .build());

        return toResponse(auth);
    }

    @Transactional
    public AuthorizationResponse voidAuthorization(UUID authId) {
        Authorization auth = authorizationRepository.findByIdForUpdate(authId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Authorization not found"));
        if("VOIDED".equals(auth.getStatus())){
            return toResponse(auth);
        }
        if(!"PENDING".equals(auth.getStatus())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot void authorization in status: "+ auth.getStatus());
        }

        Account cardholder = accountRepository.findByIdForUpdate(auth.getAccountId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        cardholder.setHeld_balance(cardholder.getHeld_balance() - auth.getAmount());
        cardholder.setAvailable_balance(cardholder.getAvailable_balance() + auth.getAmount());

        accountRepository.save(cardholder);
        Instant now = Instant.now();
        auth.setStatus("VOIDED");
        auth.setUpdatedAt(now);
        authorizationRepository.save(auth);

        // 4. Write AUTH_VOIDED to transactional outbox
        String payload = """
                {"authId":"%s","cardId":"%s","accountId":"%s","amount":%d,"currency":"%s","status":"VOIDED"}
                """.formatted(auth.getAuthId(), auth.getCardId(), auth.getAccountId(),
                auth.getAmount(), auth.getCurrency()).trim();

        outboxEventRepository.save(OutboxEvent.builder()
                .eventId(UUID.randomUUID())
                .aggregateType("AUTHORIZATION")
                .aggregateId(auth.getCardId())
                .eventType("AUTH_VOIDED")
                .payload(payload)
                .published(false)
                .createdAt(now)
                .build());

        return toResponse(auth);
    }
}
