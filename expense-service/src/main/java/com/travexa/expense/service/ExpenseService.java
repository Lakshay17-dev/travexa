package com.travexa.expense.service;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import com.travexa.common.event.Topics;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.expense.client.TripClient;
import com.travexa.expense.client.TripClient.Context;
import com.travexa.expense.domain.Expense;
import com.travexa.expense.dto.ExpenseDtos.*;
import com.travexa.expense.money.Money;
import com.travexa.expense.money.SplitCalculator;
import com.travexa.expense.repo.ExpenseRepository;
import com.travexa.expense.repo.LedgerRepository;
import com.travexa.outbox.OutboxService;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;
    private final LedgerRepository ledgers;
    private final TripClient trips;
    private final TransactionTemplate tx;
    private final OutboxService outbox;
    private final MeterRegistry meters;

    public ExpenseService(
            ExpenseRepository expenses,
            LedgerRepository ledgers,
            TripClient trips,
            TransactionTemplate tx,
            OutboxService outbox,
            MeterRegistry meters
    ) {
        this.expenses = expenses;
        this.ledgers = ledgers;
        this.trips = trips;
        this.tx = tx;
        this.outbox = outbox;
        this.meters = meters;
    }

    public ExpenseResponse create(AuthUser user, UUID tripId, ExpenseRequest request) {
        // Remote membership and role checks happen before opening a DB transaction.
        Context context = trips.context(tripId, user);
        context.requireRole(TripClient.Role.EDITOR);

        long total = Money.toMinor(request.amount());
        context.member(request.paidBy());

        Expense expense = new Expense(
                tripId,
                request.paidBy(),
                request.description().trim(),
                total,
                user.id()
        );

        Map<UUID, Long> splitShares = shares(
                request, total, context, expense.getId()
        );
        expense.replaceSplits(splitShares);

        ExpenseResponse response = tx.execute(status -> {
            lockLedger(tripId);
            expenses.save(expense);
            publishCreated(context, user, expense, total);
            return toResponse(expense);
        });

        meters.counter("travexa.expenses.created").increment();
        return Objects.requireNonNull(response);
    }

    public ExpenseResponse update(
            AuthUser user,
            UUID tripId,
            UUID expenseId,
            ExpenseRequest request
    ) {
        if (request.version() == null) {
            throw ApiException.badRequest(
                    "version is required when updating"
            );
        }

        Context context = trips.context(tripId, user);
        context.requireRole(TripClient.Role.EDITOR);

        long total = Money.toMinor(request.amount());
        context.member(request.paidBy());

        return Objects.requireNonNull(tx.execute(status -> {
            lockLedger(tripId);

            Expense expense = expenses.findByIdAndTripId(expenseId, tripId)
                    .orElseThrow(() ->
                            ApiException.notFound("Expense not found")
                    );

            requireOwnerOrCreator(context, user, expense);

            if (!Objects.equals(expense.getVersion(), request.version())) {
                throw ApiException.conflict(
                        "This expense was changed by someone else; reload and try again"
                );
            }

            Map<UUID, Long> splitShares = shares(
                    request, total, context, expense.getId()
            );

            expense.apply(
                    request.paidBy(),
                    request.description().trim(),
                    total
            );
            expense.replaceSplits(splitShares);

            expenses.flush();

            return toResponse(expense);
        }));
    }

    public void delete(AuthUser user, UUID tripId, UUID expenseId) {
        Context context = trips.context(tripId, user);
        context.requireRole(TripClient.Role.EDITOR);

        tx.executeWithoutResult(status -> {
            lockLedger(tripId);

            Expense expense = expenses.findByIdAndTripId(expenseId, tripId)
                    .orElseThrow(() ->
                            ApiException.notFound("Expense not found")
                    );

            requireOwnerOrCreator(context, user, expense);
            expenses.delete(expense);
        });
    }

    public ExpenseResponse get(
            AuthUser user,
            UUID tripId,
            UUID expenseId
    ) {
        trips.context(tripId, user);

        return Objects.requireNonNull(tx.execute(status -> {
            Expense expense = expenses.findByIdAndTripId(expenseId, tripId)
                    .orElseThrow(() ->
                            ApiException.notFound("Expense not found")
                    );

            return toResponse(expense);
        }));
    }

    public Page<ExpenseResponse> list(
            AuthUser user,
            UUID tripId,
            Pageable pageable
    ) {
        trips.context(tripId, user);

        return Objects.requireNonNull(tx.execute(status ->
                expenses.findByTripId(tripId, pageable)
                        .map(this::toResponse)
        ));
    }

    // Creates or locks the per-trip ledger row to serialize money writes.
    void lockLedger(UUID tripId) {
        ledgers.ensure(tripId);
        ledgers.lock(tripId);
    }

    private void requireOwnerOrCreator(
            Context context,
            AuthUser user,
            Expense expense
    ) {
        if (!expense.getCreatedBy().equals(user.id())
                && context.me().role() != TripClient.Role.OWNER) {
            throw ApiException.forbidden(
                    "Only the creator or the trip owner can change this expense"
            );
        }
    }

    private Map<UUID, Long> shares(
            ExpenseRequest request,
            long total,
            Context context,
            UUID seed
    ) {
        if (request.splitType() == null) {
            throw ApiException.badRequest("splitType is required");
        }

        if (request.splitType() == SplitType.EQUAL) {
            if (request.participants() == null
                    || request.participants().isEmpty()) {
                throw ApiException.badRequest(
                        "participants are required for an EQUAL split"
                );
            }

            request.participants().forEach(context::member);

            return SplitCalculator.equal(
                    total,
                    request.participants(),
                    seed
            );
        }

        if (request.shares() == null || request.shares().isEmpty()) {
            throw ApiException.badRequest(
                    "shares are required for a CUSTOM split"
            );
        }

        Map<UUID, Long> minorShares = new LinkedHashMap<>();

        request.shares().forEach((userId, amount) -> {
            context.member(userId);

            if (amount == null) {
                throw ApiException.badRequest(
                        "Custom split amounts cannot be null"
                );
            }

            minorShares.put(userId, Money.toMinor(amount));
        });

        return SplitCalculator.custom(total, minorShares);
    }

    private void publishCreated(
            Context context,
            AuthUser actor,
            Expense expense,
            long total
    ) {
        List<Recipient> recipients = expense.getSplits().stream()
                .filter(split -> !split.getUserId().equals(actor.id()))
                .map(split -> {
                    TripClient.Member member =
                            context.members().get(split.getUserId());

                    return new Recipient(
                            member.userId(),
                            member.email(),
                            member.fullName()
                    );
                })
                .toList();

        if (recipients.isEmpty()) {
            return;
        }

        DomainEvent event = DomainEvent.of(
                "EXPENSE_CREATED",
                expense.getTripId(),
                context.trip().name(),
                actor.id(),
                recipients,
                Map.of(
                        "description", expense.getDescription(),
                        "amount", Money.fromMinor(total).toPlainString(),
                        "paidByName",
                        context.member(expense.getPaidBy()).fullName()
                )
        );

        outbox.publish(
                Topics.EXPENSE_EVENTS,
                expense.getTripId().toString(),
                event
        );
    }

    private ExpenseResponse toResponse(Expense expense) {
        List<SplitResponse> splitResponses = expense.getSplits().stream()
                .map(split -> new SplitResponse(
                        split.getUserId(),
                        Money.fromMinor(split.getShareMinor())
                ))
                .toList();

        return new ExpenseResponse(
                expense.getId(),
                expense.getDescription(),
                Money.fromMinor(expense.getAmountMinor()),
                expense.getPaidBy(),
                expense.getCreatedBy(),
                expense.getCreatedAt(),
                expense.getVersion(),
                splitResponses
        );
    }
}