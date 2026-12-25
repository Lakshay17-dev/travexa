package com.travexa.trip.web;

import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.domain.TripStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public final class TripDtos {

    private TripDtos() {
    }

    public record TripRequest(
            @NotBlank
            @Size(max = 150)
            String name,

            @NotBlank
            @Size(max = 150)
            String destination,

            @NotNull
            LocalDate startDate,

            @NotNull
            LocalDate endDate
    ) {
    }

    public record StatusRequest(
            @NotNull TripStatus status
    ) {
    }

    public record RoleRequest(
            @NotNull TripRole role
    ) {
    }

    public record TripResponse(
            UUID id,
            String name,
            String destination,
            LocalDate startDate,
            LocalDate endDate,
            TripStatus status,
            UUID ownerId,
            TripRole myRole
    ) {
        public static TripResponse of(Trip trip, TripRole myRole) {
            return new TripResponse(
                    trip.getId(),
                    trip.getName(),
                    trip.getDestination(),
                    trip.getStartDate(),
                    trip.getEndDate(),
                    trip.getStatus(),
                    trip.getOwnerId(),
                    myRole
            );
        }
    }

    public record MemberResponse(
            UUID userId,
            String email,
            String fullName,
            TripRole role
    ) {
        public static MemberResponse of(TripMember member) {
            return new MemberResponse(
                    member.getUserId(),
                    member.getEmail(),
                    member.getFullName(),
                    member.getRole()
            );
        }
    }
}