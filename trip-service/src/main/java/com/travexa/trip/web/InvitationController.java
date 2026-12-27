package com.travexa.trip.web;

import com.travexa.common.security.AuthUser;
import com.travexa.trip.service.InvitationService;
import com.travexa.trip.web.InvitationDtos.InviteRequest;
import com.travexa.trip.web.InvitationDtos.InvitationResponse;
import com.travexa.trip.web.InvitationDtos.TokenRequest;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class InvitationController {

    private final InvitationService service;

    public InvitationController(InvitationService service) {
        this.service = service;
    }

    @PostMapping("/trips/{tripId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse invite(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId,
            @Valid @RequestBody InviteRequest request
    ) {
        return service.invite(
                AuthUser.from(jwt),
                tripId,
                request.email(),
                request.role()
        );
    }

    @GetMapping("/trips/{tripId}/invitations")
    public List<InvitationResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID tripId
    ) {
        return service.list(AuthUser.from(jwt), tripId);
    }

    @PostMapping("/invitations/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TokenRequest request
    ) {
        service.accept(AuthUser.from(jwt), request.token());
    }

    @PostMapping("/invitations/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TokenRequest request
    ) {
        service.reject(AuthUser.from(jwt), request.token());
    }
}
