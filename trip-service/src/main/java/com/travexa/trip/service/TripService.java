package com.travexa.trip.service;

import com.travexa.common.event.Recipient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.domain.TripStatus;
import com.travexa.trip.repository.ActivityRepository;
import com.travexa.trip.repository.TripMemberRepository;
import com.travexa.trip.repository.TripRepository;
import com.travexa.trip.web.TripDtos.MemberResponse;
import com.travexa.trip.web.TripDtos.TripRequest;
import com.travexa.trip.web.TripDtos.TripResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TripService {

    private final TripRepository trips;
    private final TripMemberRepository members;
    private final ActivityRepository activities;
    private final TripAccessService access;
    private final TripEvents events;

    public TripService(
            TripRepository trips,
            TripMemberRepository members,
            ActivityRepository activities,
            TripAccessService access,
            TripEvents events
    ) {
        this.trips = trips;
        this.members = members;
        this.activities = activities;
        this.access = access;
        this.events = events;
    }

    @Transactional
    public TripResponse create(AuthUser user, TripRequest request) {
        validateDates(request.startDate(), request.endDate());

        Trip trip = trips.save(new Trip(
                request.name().trim(),
                request.destination().trim(),
                request.startDate(),
                request.endDate(),
                user.id()
        ));

        members.save(new TripMember(
                trip.getId(),
                user.id(),
                user.email(),
                user.name(),
                TripRole.OWNER
        ));

        return TripResponse.of(trip, TripRole.OWNER);
    }

    @Transactional(readOnly = true)
    public Page<TripResponse> listMine(AuthUser user, Pageable pageable) {
        return trips.findVisibleTo(user.id(), pageable)
                .map(trip -> TripResponse.of(
                        trip,
                        members.findByTripIdAndUserId(trip.getId(), user.id())
                                .map(TripMember::getRole)
                                .orElse(TripRole.VIEWER)
                ));
    }

    @Transactional(readOnly = true)
    public TripResponse get(AuthUser user, UUID tripId) {
        TripMember member = access.requireRole(
                tripId,
                user.id(),
                TripRole.VIEWER
        );

        Trip trip = access.requireTrip(tripId);

        return TripResponse.of(trip, member.getRole());
    }

    @Transactional
    public TripResponse update(
            AuthUser user,
            UUID tripId,
            TripRequest request
    ) {
        TripMember member = access.requireRole(
                tripId,
                user.id(),
                TripRole.EDITOR
        );

        Trip trip = access.requireTrip(tripId);

        if (trip.getStatus().isClosed()) {
            throw ApiException.conflict(
                    "A " + trip.getStatus() + " trip cannot be edited"
            );
        }

        validateDates(request.startDate(), request.endDate());

        if (activities.existsOutside(
                tripId,
                request.startDate(),
                request.endDate()
        )) {
            throw ApiException.conflict(
                    "Some activities fall outside the new dates; move or delete them first"
            );
        }

        trip.updateDetails(
                request.name().trim(),
                request.destination().trim(),
                request.startDate(),
                request.endDate()
        );

        return TripResponse.of(trip, member.getRole());
    }

    @Transactional
    public TripResponse changeStatus(
            AuthUser user,
            UUID tripId,
            TripStatus next
    ) {
        TripMember member = access.requireRole(
                tripId,
                user.id(),
                TripRole.OWNER
        );

        Trip trip = access.requireTrip(tripId);

        if (!trip.getStatus().canMoveTo(next)) {
            throw ApiException.conflict(
                    "Cannot move a trip from " + trip.getStatus() + " to " + next
            );
        }

        trip.changeStatus(next);

        List<Recipient> recipients = members
                .findByTripIdOrderByFullName(tripId)
                .stream()
                .filter(m -> !m.getUserId().equals(user.id()))
                .map(m -> new Recipient(
                        m.getUserId(),
                        m.getEmail(),
                        m.getFullName()
                ))
                .toList();

        events.publish(
                "TRIP_STATUS_CHANGED",
                trip,
                user.id(),
                recipients,
                Map.of(
                        "status", next.name(),
                        "changedBy", user.name()
                )
        );

        return TripResponse.of(trip, member.getRole());
    }

    @Transactional
    public void delete(AuthUser user, UUID tripId) {
        access.requireRole(
                tripId,
                user.id(),
                TripRole.OWNER
        );

        trips.deleteById(tripId);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(
            AuthUser user,
            UUID tripId
    ) {
        access.requireRole(
                tripId,
                user.id(),
                TripRole.VIEWER
        );

        return members.findByTripIdOrderByFullName(tripId)
                .stream()
                .map(MemberResponse::of)
                .toList();
    }

    @Transactional
    public MemberResponse changeRole(
            AuthUser user,
            UUID tripId,
            UUID targetUserId,
            TripRole role
    ) {
        access.requireRole(
                tripId,
                user.id(),
                TripRole.OWNER
        );

        if (role == TripRole.OWNER) {
            throw ApiException.badRequest(
                    "Ownership transfer is not supported"
            );
        }

        TripMember target = members
                .findByTripIdAndUserId(tripId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Member not found"));

        if (target.getRole() == TripRole.OWNER) {
            throw ApiException.badRequest(
                    "The owner's role cannot be changed"
            );
        }

        target.changeRole(role);

        return MemberResponse.of(target);
    }

    @Transactional
    public void removeMember(
            AuthUser user,
            UUID tripId,
            UUID targetUserId
    ) {
        boolean self = user.id().equals(targetUserId);

        access.requireRole(
                tripId,
                user.id(),
                self ? TripRole.VIEWER : TripRole.OWNER
        );

        TripMember target = members
                .findByTripIdAndUserId(tripId, targetUserId)
                .orElseThrow(() -> ApiException.notFound("Member not found"));

        if (target.getRole() == TripRole.OWNER) {
            throw ApiException.badRequest(
                    "The owner cannot leave or be removed"
            );
        }

        members.delete(target);
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw ApiException.badRequest(
                    "endDate must not be before startDate"
            );
        }

        if (start.plusDays(365).isBefore(end)) {
            throw ApiException.badRequest(
                    "A trip cannot be longer than 365 days"
            );
        }
    }
}