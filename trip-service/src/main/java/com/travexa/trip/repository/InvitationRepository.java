package com.travexa.trip.repository;

import com.travexa.trip.domain.Invitation;
import com.travexa.trip.domain.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    Optional<Invitation> findByTokenHash(String tokenHash);

    Optional<Invitation> findByTripIdAndEmailIgnoreCaseAndStatus(
            UUID tripId,
            String email,
            InvitationStatus status
    );

    List<Invitation> findByTripId(UUID tripId);

    List<Invitation> findByTripIdOrderByCreatedAtDesc(UUID tripId);
}
