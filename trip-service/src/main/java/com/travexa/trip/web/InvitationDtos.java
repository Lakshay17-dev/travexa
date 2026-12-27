package com.travexa.trip.web;

import com.travexa.trip.domain.Invitation;
import com.travexa.trip.domain.InvitationStatus;
import com.travexa.trip.domain.TripRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class InvitationDtos {

    private InvitationDtos() {
    }

    public record InviteRequest(
            @NotBlank @Email String email,
            @NotNull TripRole role
    ) {
    }

    public record TokenRequest(
            @NotBlank String token
    ) {
    }

    public record InvitationResponse(
            UUID id,
            String email,
            TripRole role,
            InvitationStatus status,
            Instant expiresAt
    ) {
        public static InvitationResponse of(Invitation invitation) {
            return new InvitationResponse(
                    invitation.getId(),
                    invitation.getEmail(),
                    invitation.getRole(),
                    invitation.getStatus(),
                    invitation.getExpiresAt()
            );
        }
    }
}
