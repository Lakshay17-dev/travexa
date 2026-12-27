package com.travexa.trip.web;

import com.travexa.common.security.AuthUser;
import com.travexa.trip.service.ActivityService;
import com.travexa.trip.web.TripDtos.ActivityRequest;
import com.travexa.trip.web.TripDtos.ActivityResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}")
public class ActivityController {

    private final ActivityService service;

    public ActivityController(ActivityService service) {
        this.service = service;
    }

    @PostMapping("/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @Valid @RequestBody ActivityRequest request
    ) {
        return service.create(AuthUser.from(jwt), tripId, request);
    }

    @GetMapping("/activities")
    public List<ActivityResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId
    ) {
        return service.list(AuthUser.from(jwt), tripId);
    }

    @GetMapping("/itinerary")
    public Map<LocalDate, List<ActivityResponse>> itinerary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId
    ) {
        return service.itinerary(AuthUser.from(jwt), tripId);
    }

    @PutMapping("/activities/{activityId}")
    public ActivityResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID activityId,
            @Valid @RequestBody ActivityRequest request
    ) {
        return service.update(
                AuthUser.from(jwt),
                tripId,
                activityId,
                request
        );
    }

    @DeleteMapping("/activities/{activityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @PathVariable UUID activityId
    ) {
        service.delete(AuthUser.from(jwt), tripId, activityId);
    }
}