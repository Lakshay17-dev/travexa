package com.travexa.trip.web;

import com.travexa.common.security.AuthUser;
import com.travexa.trip.service.TripService;
import com.travexa.trip.web.TripDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {

    private final TripService service;

    public TripController(TripService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TripRequest request) {
        return service.create(AuthUser.from(jwt), request);
    }

    @GetMapping
    public PagedModel<TripResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            Pageable pageable) {
        return new PagedModel<>(service.listMine(AuthUser.from(jwt), pageable));
    }

    @GetMapping("/{id}")
    public TripResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        return service.get(AuthUser.from(jwt), id);
    }

    @PutMapping("/{id}")
    public TripResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody TripRequest request) {
        return service.update(AuthUser.from(jwt), id, request);
    }

    @PatchMapping("/{id}/status")
    public TripResponse status(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request) {
        return service.changeStatus(AuthUser.from(jwt), id, request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        service.delete(AuthUser.from(jwt), id);
    }

    @GetMapping("/{id}/members")
    public List<MemberResponse> members(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        return service.listMembers(AuthUser.from(jwt), id);
    }

    @PatchMapping("/{id}/members/{userId}")
    public MemberResponse changeRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID userId,
            @Valid @RequestBody RoleRequest request) {
        return service.changeRole(AuthUser.from(jwt), id, userId, request.role());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID userId) {
        service.removeMember(AuthUser.from(jwt), id, userId);
    }
}