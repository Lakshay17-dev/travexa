package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Activity;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.domain.TripStatus;
import com.travexa.trip.repository.ActivityRepository;
import com.travexa.trip.web.TripDtos.ActivityRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private TripAccessService access;

    @InjectMocks
    private ActivityService activityService;

    private UUID tripId;
    private UUID userId;
    private Trip trip;
    private AuthUser user;

    @BeforeEach
    void setUp() {
        tripId = UUID.randomUUID();
        userId = UUID.randomUUID();

        trip = mock(Trip.class);
        lenient().when(trip.getStartDate()).thenReturn(LocalDate.of(2026, 12, 1));
        lenient().when(trip.getEndDate()).thenReturn(LocalDate.of(2026, 12, 31));
        lenient().when(trip.getStatus()).thenReturn(TripStatus.ONGOING);

        user = new AuthUser(
                userId,
                "traveller@example.com",
                "Test Traveller",
                List.of("USER"),
                "test-token"
        );
    }

    @Test
    void createValidActivity() {
        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);
        when(activityRepository.save(any(Activity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = activityService.create(
                user, tripId,
                new ActivityRequest(
                        "Visit museum",
                        "Explore the city museum",
                        "Delhi",
                        LocalDate.of(2026, 12, 10),
                        LocalTime.of(10, 0),
                        LocalTime.of(12, 0)
                )
        );

        assertThat(response.id()).isNotNull();
        assertThat(response.title()).isEqualTo("Visit museum");
        assertThat(response.date()).isEqualTo(LocalDate.of(2026, 12, 10));
        verify(activityRepository).save(any(Activity.class));
    }

    @Test
    void createRejectsActivityBeforeTripStart() {
        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);

        assertThatThrownBy(() -> activityService.create(
                user, tripId,
                new ActivityRequest(
                        "Early activity", null, null,
                        LocalDate.of(2026, 11, 30), null, null
                )
        )).isInstanceOf(ApiException.class);

        verify(activityRepository, never()).save(any());
    }

    @Test
    void createRejectsActivityAfterTripEnd() {
        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);

        assertThatThrownBy(() -> activityService.create(
                user, tripId,
                new ActivityRequest(
                        "Late activity", null, null,
                        LocalDate.of(2027, 1, 1), null, null
                )
        )).isInstanceOf(ApiException.class);

        verify(activityRepository, never()).save(any());
    }

    @Test
    void createRejectsEndTimeNotAfterStartTime() {
        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);

        assertThatThrownBy(() -> activityService.create(
                user, tripId,
                new ActivityRequest(
                        "Invalid timing", null, null,
                        LocalDate.of(2026, 12, 10),
                        LocalTime.of(12, 0),
                        LocalTime.of(11, 0)
                )
        )).isInstanceOf(ApiException.class);

        verify(activityRepository, never()).save(any());
    }

    @Test
    void createRejectsClosedTrip() {
        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);
        when(trip.getStatus()).thenReturn(TripStatus.CANCELLED);

        assertThatThrownBy(() -> activityService.create(
                user, tripId,
                new ActivityRequest(
                        "Museum", null, null,
                        LocalDate.of(2026, 12, 10), null, null
                )
        )).isInstanceOf(ApiException.class);

        verify(activityRepository, never()).save(any());
    }

    @Test
    void listReturnsActivitiesInRepositoryOrder() {
        when(access.requireRole(tripId, userId, TripRole.VIEWER)).thenReturn(null);

        Activity first = new Activity(
                tripId, "Breakfast", null, null,
                LocalDate.of(2026, 12, 10),
                LocalTime.of(8, 0), LocalTime.of(9, 0), userId
        );

        when(activityRepository.findByTripIdOrderByActivityDateAscStartTimeAsc(tripId))
                .thenReturn(List.of(first));

        var result = activityService.list(user, tripId);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().title()).isEqualTo("Breakfast");
    }

    @Test
    void itineraryGroupsActivitiesByDateInAscendingOrder() {
        when(access.requireRole(tripId, userId, TripRole.VIEWER)).thenReturn(null);

        Activity later = new Activity(
                tripId, "Dinner", null, null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(19, 0), LocalTime.of(20, 0), userId
        );

        Activity earlier = new Activity(
                tripId, "Breakfast", null, null,
                LocalDate.of(2026, 12, 10),
                LocalTime.of(8, 0), LocalTime.of(9, 0), userId
        );

        when(activityRepository.findByTripIdOrderByActivityDateAscStartTimeAsc(tripId))
                .thenReturn(List.of(later, earlier));

        var result = activityService.itinerary(user, tripId);

        assertThat(result.keySet()).containsExactly(
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 12)
        );
        assertThat(result.get(LocalDate.of(2026, 12, 10)))
                .extracting("title")
                .containsExactly("Breakfast");
    }

    @Test
    void updateRejectsUnknownActivity() {
        UUID activityId = UUID.randomUUID();

        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);
        when(activityRepository.findByIdAndTripId(activityId, tripId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> activityService.update(
                user, tripId, activityId,
                new ActivityRequest(
                        "Updated", null, null,
                        LocalDate.of(2026, 12, 10), null, null
                )
        )).isInstanceOf(ApiException.class);
    }

    @Test
    void deleteRejectsUnknownActivity() {
        UUID activityId = UUID.randomUUID();

        when(access.requireRole(tripId, userId, TripRole.EDITOR)).thenReturn(null);
        when(access.requireTrip(tripId)).thenReturn(trip);
        when(activityRepository.findByIdAndTripId(activityId, tripId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> activityService.delete(user, tripId, activityId))
                .isInstanceOf(ApiException.class);

        verify(activityRepository, never()).delete(any(Activity.class));
    }
}
