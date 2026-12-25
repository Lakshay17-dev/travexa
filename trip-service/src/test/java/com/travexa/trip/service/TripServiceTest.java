package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.domain.TripStatus;
import com.travexa.trip.repository.ActivityRepository;
import com.travexa.trip.repository.TripMemberRepository;
import com.travexa.trip.repository.TripRepository;
import com.travexa.trip.web.TripDtos.TripRequest;
import com.travexa.trip.web.TripDtos.TripResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    @Mock
    private TripRepository trips;

    @Mock
    private TripMemberRepository members;

    @Mock
    private ActivityRepository activities;

    @Mock
    private TripAccessService access;

    @Mock
    private TripEvents events;

    private TripService service;

    private AuthUser user;

    private UUID userId;

    private UUID tripId;

    @BeforeEach
    void setUp() {
        service = new TripService(trips, members, activities, access, events);

        userId = UUID.randomUUID();
        tripId = UUID.randomUUID();

        user = new AuthUser(
                userId,
                "traveller@example.com",
                "Test Traveller",
                List.of("USER"),
                "test-token"
        );
    }

    @Test
    void createShouldSaveTripAndOwnerMembership() {
        TripRequest request = new TripRequest(
                "  Japan Trip  ",
                "  Tokyo  ",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 20)
        );

        when(trips.save(any(Trip.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(members.save(any(TripMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = service.create(user, request);

        assertThat(response.name()).isEqualTo("Japan Trip");
        assertThat(response.destination()).isEqualTo("Tokyo");
        assertThat(response.ownerId()).isEqualTo(userId);
        assertThat(response.myRole()).isEqualTo(TripRole.OWNER);
        assertThat(response.status()).isEqualTo(TripStatus.PLANNED);

        ArgumentCaptor<Trip> tripCaptor =
                ArgumentCaptor.forClass(Trip.class);

        verify(trips).save(tripCaptor.capture());

        Trip savedTrip = tripCaptor.getValue();

        assertThat(savedTrip.getOwnerId()).isEqualTo(userId);
        assertThat(savedTrip.getName()).isEqualTo("Japan Trip");

        ArgumentCaptor<TripMember> memberCaptor =
                ArgumentCaptor.forClass(TripMember.class);

        verify(members).save(memberCaptor.capture());

        TripMember savedMember = memberCaptor.getValue();

        assertThat(savedMember.getTripId()).isEqualTo(savedTrip.getId());
        assertThat(savedMember.getUserId()).isEqualTo(userId);
        assertThat(savedMember.getEmail()).isEqualTo(user.email());
        assertThat(savedMember.getRole()).isEqualTo(TripRole.OWNER);

        verify(events, never()).publish(
                any(), any(), any(), anyList(), anyMap()
        );
    }

    @Test
    void createShouldRejectEndDateBeforeStartDate() {
        TripRequest request = new TripRequest(
                "Japan Trip",
                "Tokyo",
                LocalDate.of(2027, 4, 20),
                LocalDate.of(2027, 4, 10)
        );

        assertThatThrownBy(() -> service.create(user, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("endDate must not be before startDate");

        verify(trips, never()).save(any(Trip.class));
        verify(members, never()).save(any(TripMember.class));
    }

    @Test
    void changeStatusShouldUpdateTripAndPublishEvent() {
        Trip trip = new Trip(
                "Japan Trip",
                "Tokyo",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 20),
                userId
        );

        TripMember owner = new TripMember(
                trip.getId(),
                userId,
                user.email(),
                user.name(),
                TripRole.OWNER
        );

        when(access.requireRole(trip.getId(), userId, TripRole.OWNER))
                .thenReturn(owner);

        when(access.requireTrip(trip.getId()))
                .thenReturn(trip);

        when(members.findByTripIdOrderByFullName(trip.getId()))
                .thenReturn(List.of(owner));

        TripResponse response = service.changeStatus(
                user,
                trip.getId(),
                TripStatus.ONGOING
        );

        assertThat(response.status()).isEqualTo(TripStatus.ONGOING);
        assertThat(response.myRole()).isEqualTo(TripRole.OWNER);
        assertThat(trip.getStatus()).isEqualTo(TripStatus.ONGOING);

        verify(events).publish(
                eq("TRIP_STATUS_CHANGED"),
                eq(trip),
                eq(userId),
                eq(List.of()),
                anyMap()
        );
    }

    @Test
    void changeStatusShouldRejectInvalidTransition() {
        Trip trip = new Trip(
                "Japan Trip",
                "Tokyo",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 20),
                userId
        );

        trip.changeStatus(TripStatus.PLANNED);

        TripMember owner = new TripMember(
                trip.getId(),
                userId,
                user.email(),
                user.name(),
                TripRole.OWNER
        );

        when(access.requireRole(trip.getId(), userId, TripRole.OWNER))
                .thenReturn(owner);

        when(access.requireTrip(trip.getId()))
                .thenReturn(trip);

        assertThatThrownBy(() -> service.changeStatus(
                user,
                trip.getId(),
                TripStatus.COMPLETED
        ))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Cannot move a trip");

        assertThat(trip.getStatus()).isEqualTo(TripStatus.PLANNED);

        verify(events, never()).publish(
                any(), any(), any(), anyList(), anyMap()
        );
    }
}