package com.travexa.trip.repository;

import com.travexa.trip.domain.TripDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripDocumentRepository extends JpaRepository<TripDocument, UUID> {

    List<TripDocument> findByTripIdOrderByUploadedAtDesc(UUID tripId);

    Optional<TripDocument> findByIdAndTripId(UUID id, UUID tripId);

    boolean existsByStoredName(String storedName);
}