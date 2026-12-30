package com.travexa.expense.web;

import com.travexa.common.security.AuthUser;
import com.travexa.expense.service.LedgerService;
import com.travexa.expense.web.SettlementDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/trips/{tripId}")
public class LedgerController {

    private final LedgerService service;

    public LedgerController(LedgerService service) {
        this.service = service;
    }

    @GetMapping("/balances")
    public List<BalanceResponse> balances(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId) {
        return service.balances(AuthUser.from(jwt), tripId);
    }

    @GetMapping("/settlement-suggestions")
    public List<TransferResponse> suggestions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId) {
        return service.suggestions(AuthUser.from(jwt), tripId);
    }

    @GetMapping("/settlements")
    public List<SettlementResponse> history(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId) {
        return service.history(AuthUser.from(jwt), tripId);
    }

    @PostMapping("/settlements")
    public ResponseEntity<SettlementResponse> record(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody SettlementRequest request) {

        var outcome = service.record(
                AuthUser.from(jwt), tripId, request, key);

        return ResponseEntity
                .status(outcome.created() ? 201 : 200)
                .body(outcome.body());
    }
}