package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Activity;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.ActivityRepository;
import com.travexa.trip.web.TripDtos.ActivityRequest;
import com.travexa.trip.web.TripDtos.ActivityResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ActivityService {

    private final ActivityRepository activities;
    private final TripAccessService access;

    public ActivityService(
            ActivityRepository activities,
            TripAccessService access
    ) {
        this.activities = activities;
        this.access = access;
    }

    @Transactional
    public ActivityResponse create(
            AuthUser user,
            UUID tripId,
            ActivityRequest request
    ) {
        access.requireRole(tripId, user.id(), TripRole.EDITOR);
        Trip trip = access.requireTrip(tripId);

        validate(trip, request);

        Activity activity = new Activity(
                tripId,
                request.title().trim(),
                request.description(),
                request.location(),
                request.date(),
                request.startTime(),
                request.endTime(),
                user.id()
        );

        return ActivityResponse.of(activities.save(activity));
    }

    @Transactional
    public ActivityResponse update(
            AuthUser user,
            UUID tripId,
            UUID activityId,
            ActivityRequest request
    ) {
        access.requireRole(tripId, user.id(), TripRole.EDITOR);
        Trip trip = access.requireTrip(tripId);

        validate(trip, request);

        Activity activity = activities.findByIdAndTripId(activityId, tripId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Activity not found"
                ));

        activity.updateDetails(
                request.title().trim(),
                request.description(),
                request.location(),
                request.date(),
                request.startTime(),
                request.endTime()
        );

        return ActivityResponse.of(activity);
    }

    @Transactional
    public void delete(
            AuthUser user,
            UUID tripId,
            UUID activityId
    ) {
        access.requireRole(tripId, user.id(), TripRole.EDITOR);
        Trip trip = access.requireTrip(tripId);

        validateTripCanBeModified(trip);

        Activity activity = activities.findByIdAndTripId(activityId, tripId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Activity not found"
                ));

        activities.delete(activity);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> list(AuthUser user, UUID tripId) {
        access.requireRole(tripId, user.id(), TripRole.VIEWER);

        return activities
                .findByTripIdOrderByActivityDateAscStartTimeAsc(tripId)
                .stream()
                .map(ActivityResponse::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<ActivityResponse>> itinerary(
            AuthUser user,
            UUID tripId
    ) {
        return list(user, tripId)
                .stream()
                .collect(Collectors.groupingBy(
                        ActivityResponse::date,
                        TreeMap::new,
                        Collectors.toList()
                ));
    }

    private void validate(Trip trip, ActivityRequest request) {
        validateTripCanBeModified(trip);

        if (request.date().isBefore(trip.getStartDate())
                || request.date().isAfter(trip.getEndDate())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Activity date must be between "
                            + trip.getStartDate()
                            + " and "
                            + trip.getEndDate()
            );
        }

        if (request.startTime() != null
                && request.endTime() != null
                && !request.endTime().isAfter(request.startTime())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "endTime must be after startTime"
            );
        }
    }

    private void validateTripCanBeModified(Trip trip) {
        if (trip.getStatus().isClosed()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "A " + trip.getStatus() + " trip cannot be changed"
            );
        }
    }
}