package com.travexa.trip.repository;

import com.travexa.trip.domain.TripMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripMemberRepository extends JpaRepository<TripMember, UUID> {

    Optional<TripMember> findByTripIdAndUserId(UUID tripId, UUID userId);

    List<TripMember> findByTripId(UUID tripId);

    List<TripMember> findByTripIdOrderByFullName(UUID tripId);

    boolean existsByTripIdAndUserId(UUID tripId, UUID userId);

    void deleteByTripIdAndUserId(UUID tripId, UUID userId);

    boolean existsByTripIdAndEmailIgnoreCase(UUID tripId, String email);

    List<TripMember> findByTripIdAndRole(UUID tripId, com.travexa.trip.domain.TripRole role);
}
