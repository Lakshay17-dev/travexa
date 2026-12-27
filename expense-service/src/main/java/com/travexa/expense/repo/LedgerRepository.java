package com.travexa.expense.repo;

import com.travexa.expense.domain.TripLedger;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerRepository
        extends JpaRepository<TripLedger, UUID> {

    @Modifying
    @Query(
        value = """
            INSERT INTO trip_ledgers (trip_id)
            VALUES (:tripId)
            ON CONFLICT DO NOTHING
            """,
        nativeQuery = true
    )
    void ensure(@Param("tripId") UUID tripId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from TripLedger l where l.tripId = :tripId")
    Optional<TripLedger> lock(@Param("tripId") UUID tripId);
}