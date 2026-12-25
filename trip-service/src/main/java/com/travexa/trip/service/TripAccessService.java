package com.travexa.trip.service;

import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.TripMemberRepository;
import com.travexa.trip.repository.TripRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TripAccessService {

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;

    public TripAccessService(
            TripRepository tripRepository,
            TripMemberRepository tripMemberRepository
    ) {
        this.tripRepository = tripRepository;
        this.tripMemberRepository = tripMemberRepository;
    }

    public Trip requireTrip(UUID tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Trip not found"
                ));
    }

    public TripMember requireRole(
            UUID tripId,
            UUID userId,
            TripRole minimumRole
    ) {
        TripMember member = tripMemberRepository
                .findByTripIdAndUserId(tripId, userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Trip not found"
                ));

        if (!member.getRole().atLeast(minimumRole)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You do not have permission to perform this action"
            );
        }

        return member;
    }
}