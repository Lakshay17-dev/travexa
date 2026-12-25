package com.travexa.trip.repository;

import com.travexa.trip.domain.Activity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {

    List<Activity> findByTripIdOrderByActivityDateAscStartTimeAsc(UUID tripId);

    Optional<Activity> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);

    @Query("""
            SELECT COUNT(a) > 0
            FROM Activity a
            WHERE a.tripId = :tripId
              AND (a.activityDate < :start OR a.activityDate > :end)
            """)
    boolean existsOutside(
            @Param("tripId") UUID tripId,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end
    );
}