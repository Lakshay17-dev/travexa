package com.travexa.expense.service;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import com.travexa.common.event.Topics;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.expense.client.TripClient;
import com.travexa.expense.client.TripClient.Context;
import com.travexa.expense.domain.Settlement;
import com.travexa.expense.money.BalanceCalculator;
import com.travexa.expense.money.BalanceCalculator.Line;
import com.travexa.expense.money.BalanceCalculator.Payment;
import com.travexa.expense.money.Money;
import com.travexa.expense.money.SettlementPlanner;
import com.travexa.expense.repo.ExpenseRepository;
import com.travexa.expense.repo.LedgerRepository;
import com.travexa.expense.repo.SettlementRepository;
import com.travexa.expense.web.SettlementDtos.*;
import com.travexa.outbox.OutboxService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LedgerService {

    public record Outcome(SettlementResponse body, boolean created) {}

    private final ExpenseRepository expenses;
    private final SettlementRepository settlements;
    private final LedgerRepository ledgers;
    private final TripClient trips;
    private final TransactionTemplate tx;
    private final OutboxService outbox;

    public LedgerService(
            ExpenseRepository expenses,
            SettlementRepository settlements,
            LedgerRepository ledgers,
            TripClient trips,
            TransactionTemplate tx,
            OutboxService outbox) {
        this.expenses = expenses;
        this.settlements = settlements;
        this.ledgers = ledgers;
        this.trips = trips;
        this.tx = tx;
        this.outbox = outbox;
    }

    public List<BalanceResponse> balances(AuthUser user, UUID tripId) {
        Context context = trips.context(tripId, user);

        Map<UUID, Long> balances = Objects.requireNonNull(
                tx.execute(status ->
                        currentBalances(tripId, context.members().keySet())));

        return context.members().values().stream()
                .map(member -> new BalanceResponse(
                        member.userId(),
                        member.fullName(),
                        Money.fromMinor(
                                balances.getOrDefault(member.userId(), 0L))))
                .toList();
    }

    public List<TransferResponse> suggestions(AuthUser user, UUID tripId) {
        Context context = trips.context(tripId, user);

        Map<UUID, Long> balances = Objects.requireNonNull(
                tx.execute(status ->
                        currentBalances(tripId, context.members().keySet())));

        return SettlementPlanner.plan(balances).stream()
                .map(transfer -> new TransferResponse(
                        transfer.from(),
                        name(context, transfer.from()),
                        transfer.to(),
                        name(context, transfer.to()),
                        Money.fromMinor(transfer.amount())))
                .toList();
    }

    public List<SettlementResponse> history(AuthUser user, UUID tripId) {
        trips.context(tripId, user);

        return Objects.requireNonNull(tx.execute(status ->
                settlements.findByTripIdOrderByCreatedAtDesc(tripId)
                        .stream()
                        .map(SettlementResponse::of)
                        .toList()));
    }

    public Outcome record(
            AuthUser user,
            UUID tripId,
            SettlementRequest request,
            String key) {

        if (key == null || key.isBlank() || key.length() > 100) {
            throw ApiException.badRequest(
                    "Idempotency-Key is required (max 100 characters)");
        }

        Context context = trips.context(tripId, user);
        context.requireRole(TripClient.Role.EDITOR);

        context.member(request.fromUser());
        context.member(request.toUser());

        if (request.fromUser().equals(request.toUser())) {
            throw ApiException.badRequest(
                    "Payer and receiver must differ");
        }

        boolean involved =
                user.id().equals(request.fromUser())
                || user.id().equals(request.toUser())
                || context.me().role() == TripClient.Role.OWNER;

        if (!involved) {
            throw ApiException.forbidden(
                    "Only the payer, receiver or trip owner can record this payment");
        }

        long amount = Money.toMinor(request.amount());

        return Objects.requireNonNull(tx.execute(status -> {

            // Serialize all money operations for this trip.
            ledgers.ensure(tripId);
            ledgers.lock(tripId).orElseThrow(
                    () -> new IllegalStateException(
                            "Trip ledger row could not be locked"));

            Optional<Settlement> existing =
                    settlements.findByTripIdAndIdempotencyKey(tripId, key);

            if (existing.isPresent()) {
                Settlement previous = existing.get();

                boolean same =
                        previous.getFromUser().equals(request.fromUser())
                        && previous.getToUser().equals(request.toUser())
                        && previous.getAmountMinor() == amount;

                if (!same) {
                    throw ApiException.conflict(
                            "Idempotency-Key was already used for a different payment");
                }

                return new Outcome(
                        SettlementResponse.of(previous), false);
            }

            Map<UUID, Long> balances =
                    currentBalances(tripId, context.members().keySet());

            long owed = Math.negateExact(
                    Math.min(0L, balances.getOrDefault(request.fromUser(), 0L)));

            long due = Math.max(
                    0L, balances.getOrDefault(request.toUser(), 0L));

            if (amount > owed || amount > due) {
                throw ApiException.conflict(
                        "Amount exceeds what is owed: payer owes "
                        + Money.fromMinor(owed)
                        + ", receiver is owed "
                        + Money.fromMinor(due));
            }

            Settlement saved = settlements.save(
                    new Settlement(
                            tripId,
                            request.fromUser(),
                            request.toUser(),
                            amount,
                            key,
                            user.id()));

            publish(context, user, saved);

            return new Outcome(SettlementResponse.of(saved), true);
        }));
    }

    // Must execute inside a transaction because expense splits are loaded
    // as part of the expense query.
    Map<UUID, Long> currentBalances(
            UUID tripId,
            Collection<UUID> memberIds) {

        List<Line> lines = expenses.findAllByTripId(tripId).stream()
                .map(expense -> new Line(
                        expense.getPaidBy(),
                        expense.getAmountMinor(),
                        expense.getSplits().stream()
                                .collect(Collectors.toMap(
                                        split -> split.getUserId(),
                                        split -> split.getShareMinor()))))
                .toList();

        List<Payment> payments =
                settlements.findByTripIdOrderByCreatedAtDesc(tripId)
                        .stream()
                        .map(settlement -> new Payment(
                                settlement.getFromUser(),
                                settlement.getToUser(),
                                settlement.getAmountMinor()))
                        .toList();

        return BalanceCalculator.compute(memberIds, lines, payments);
    }

    private void publish(
            Context context,
            AuthUser actor,
            Settlement settlement) {

        var from = context.member(settlement.getFromUser());
        var to = context.member(settlement.getToUser());

        DomainEvent event = DomainEvent.of(
                "SETTLEMENT_RECORDED",
                settlement.getTripId(),
                context.trip().name(),
                actor.id(),
                List.of(
                        new Recipient(
                                from.userId(), from.email(), from.fullName()),
                        new Recipient(
                                to.userId(), to.email(), to.fullName())),
                Map.of(
                        "fromName", from.fullName(),
                        "toName", to.fullName(),
                        "amount",
                        Money.fromMinor(settlement.getAmountMinor())
                                .toPlainString()));

        outbox.publish(
                Topics.EXPENSE_EVENTS,
                settlement.getTripId().toString(),
                event);
    }

    private String name(Context context, UUID id) {
        var member = context.members().get(id);
        return member == null ? "Former member" : member.fullName();
    }
}