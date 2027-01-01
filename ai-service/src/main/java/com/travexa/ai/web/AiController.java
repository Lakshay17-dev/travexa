package com.travexa.ai.web;

import com.travexa.ai.guard.AiGuard;
import com.travexa.ai.service.ExpenseDraftService;
import com.travexa.ai.service.ItineraryService;
import com.travexa.ai.service.SummaryService;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    public record ParseRequest(
            @NotNull UUID tripId,
            @NotBlank @Size(max = 500) String text
    ) {}

    public record ItineraryRequest(
            @Size(max = 500) String preferences
    ) {}

    private final ExpenseDraftService expenseDraftService;
    private final ItineraryService itineraryService;
    private final SummaryService summaryService;
    private final AiGuard aiGuard;

    public AiController(
            ExpenseDraftService expenseDraftService,
            ItineraryService itineraryService,
            SummaryService summaryService,
            AiGuard aiGuard
    ) {
        this.expenseDraftService = expenseDraftService;
        this.itineraryService = itineraryService;
        this.summaryService = summaryService;
        this.aiGuard = aiGuard;
    }

    @PostMapping("/expenses/parse")
    public ExpenseDraftService.Draft parseExpense(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ParseRequest request
    ) {
        return guarded(() -> expenseDraftService.parse(
                request.tripId(),
                request.text(),
                AuthUser.from(jwt)
        ));
    }

    @PostMapping("/trips/{tripId}/itinerary-suggestions")
    public List<ItineraryService.Suggestion> suggestItinerary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @Valid @RequestBody ItineraryRequest request
    ) {
        return guarded(() -> itineraryService.suggest(
                tripId,
                request.preferences(),
                AuthUser.from(jwt)
        ));
    }

    @GetMapping("/trips/{tripId}/summary")
    public String tripSummary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId
    ) {
        return guarded(() -> summaryService.summarize(
                tripId,
                AuthUser.from(jwt)
        ));
    }

    private <T> T guarded(java.util.function.Supplier<T> operation) {
        aiGuard.acquire();
        try {
            return operation.get();
        } finally {
            aiGuard.release();
        }
    }
}