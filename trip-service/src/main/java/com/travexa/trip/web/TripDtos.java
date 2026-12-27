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
    public record ActivityRequest(
            @NotBlank
            @Size(max = 150)
            String title,

            @Size(max = 5000)
            String description,

            @Size(max = 200)
            String location,

            @NotNull
            LocalDate date,

            java.time.LocalTime startTime,

            java.time.LocalTime endTime
    ) {
    }

    public record ActivityResponse(
            UUID id,
            UUID tripId,
            String title,
            String description,
            String location,
            LocalDate date,
            java.time.LocalTime startTime,
            java.time.LocalTime endTime,
            UUID createdBy
    ) {
        public static ActivityResponse of(com.travexa.trip.domain.Activity activity) {
            return new ActivityResponse(
                    activity.getId(),
                    activity.getTripId(),
                    activity.getTitle(),
                    activity.getDescription(),
                    activity.getLocation(),
                    activity.getActivityDate(),
                    activity.getStartTime(),
                    activity.getEndTime(),
                    activity.getCreatedBy()
            );
        }
    }

    public record DocumentResponse(
            UUID id,
            UUID tripId,
            String originalName,
            String contentType,
            Long sizeBytes,
            UUID uploadedBy,
            java.time.Instant uploadedAt
    ) {
        public static DocumentResponse of(
                com.travexa.trip.domain.TripDocument document
        ) {
            return new DocumentResponse(
                    document.getId(),
                    document.getTripId(),
                    document.getOriginalName(),
                    document.getContentType(),
                    document.getSizeBytes(),
                    document.getUploadedBy(),
                    document.getUploadedAt()
            );
        }
    }
}
