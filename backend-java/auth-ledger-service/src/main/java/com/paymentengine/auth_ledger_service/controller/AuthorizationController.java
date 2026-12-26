package com.paymentengine.auth_ledger_service.controller;

import com.paymentengine.auth_ledger_service.dto.AuthorizationRequest;
import com.paymentengine.auth_ledger_service.dto.AuthorizationResponse;
import com.paymentengine.auth_ledger_service.service.AuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/authorizations")
@RequiredArgsConstructor
public class AuthorizationController {
    private final AuthorizationService authorizationService;

    @PostMapping
    public ResponseEntity<AuthorizationResponse> authorize(@RequestHeader("Idempotency-Key") String idempotencyKey, @Valid @RequestBody AuthorizationRequest request){
        AuthorizationResponse response = authorizationService.authorize(idempotencyKey, request);
        HttpStatus status = "PENDING".equals(response.status())? HttpStatus.CREATED: HttpStatus.PAYMENT_REQUIRED;
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping("/{authId}/capture")
    public ResponseEntity<AuthorizationResponse> capture(@PathVariable UUID authId){
        return ResponseEntity.ok(authorizationService.capture(authId));
    }

    @PostMapping("/{authId}/void")
    public ResponseEntity<AuthorizationResponse> voidCapture(@PathVariable UUID authId){
        return ResponseEntity.ok(authorizationService.voidAuthorization(authId));
    }
}
