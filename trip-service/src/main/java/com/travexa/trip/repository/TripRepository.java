package com.travexa.trip.repository;

import com.travexa.trip.domain.Trip;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {

    @Query("""
            SELECT t
            FROM Trip t
            WHERE t.ownerId = :userId
               OR EXISTS (
                    SELECT tm.id
                    FROM TripMember tm
                    WHERE tm.tripId = t.id
                      AND tm.userId = :userId
               )
            """)
    Page<Trip> findVisibleTo(
            @Param("userId") UUID userId,
            Pageable pageable
    );
}