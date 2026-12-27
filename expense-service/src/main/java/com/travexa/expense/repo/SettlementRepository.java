package com.travexa.expense.repo;

import com.travexa.expense.domain.Settlement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementRepository
        extends JpaRepository<Settlement, UUID> {

    List<Settlement> findByTripIdOrderByCreatedAtDesc(UUID tripId);

    Optional<Settlement> findByTripIdAndIdempotencyKey(
            UUID tripId, String key);
}