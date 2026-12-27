package com.travexa.expense.web;

import com.travexa.common.security.AuthUser;
import com.travexa.expense.dto.ExpenseDtos.ExpenseRequest;
import com.travexa.expense.dto.ExpenseDtos.ExpenseResponse;
import com.travexa.expense.service.ExpenseService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/expenses")
public class ExpenseController {

    private final ExpenseService expenses;

    public ExpenseController(ExpenseService expenses) {
        this.expenses = expenses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @Valid @RequestBody ExpenseRequest request
    ) {
        return expenses.create(AuthUser.from(jwt), tripId, request);
    }

    @GetMapping
    public Page<ExpenseResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            Pageable pageable
    ) {
        return expenses.list(AuthUser.from(jwt), tripId, pageable);
    }

    @GetMapping("/{expenseId}")
    public ExpenseResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID expenseId
    ) {
        return expenses.get(AuthUser.from(jwt), tripId, expenseId);
    }

    @PutMapping("/{expenseId}")
    public ExpenseResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID expenseId,
            @Valid @RequestBody ExpenseRequest request
    ) {
        return expenses.update(
                AuthUser.from(jwt), tripId, expenseId, request
        );
    }

    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID expenseId
    ) {
        expenses.delete(AuthUser.from(jwt), tripId, expenseId);
    }
}