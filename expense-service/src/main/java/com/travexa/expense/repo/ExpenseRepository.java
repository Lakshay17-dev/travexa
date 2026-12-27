package com.travexa.expense.repo;

import com.travexa.expense.domain.Expense;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    Page<Expense> findByTripId(UUID tripId, Pageable pageable);

    Optional<Expense> findByIdAndTripId(UUID id, UUID tripId);

    @EntityGraph(attributePaths = "splits")
    List<Expense> findAllByTripId(UUID tripId);
}