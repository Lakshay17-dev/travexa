package com.travexa.expense.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.expense.client.TripClient;
import com.travexa.expense.client.TripClient.Context;
import com.travexa.expense.client.TripClient.Member;
import com.travexa.expense.client.TripClient.TripInfo;
import com.travexa.expense.domain.Expense;
import com.travexa.expense.domain.Settlement;
import com.travexa.expense.repo.ExpenseRepository;
import com.travexa.expense.repo.LedgerRepository;
import com.travexa.expense.repo.SettlementRepository;
import com.travexa.expense.web.SettlementDtos.SettlementRequest;
import com.travexa.outbox.OutboxService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LedgerServiceTest {

    private final UUID tripId = UUID.randomUUID();
    private final UUID payer = UUID.randomUUID();
    private final UUID receiver = UUID.randomUUID();
    private final UUID outsider = UUID.randomUUID();

    private ExpenseRepository expenses;
    private SettlementRepository settlements;
    private LedgerRepository ledgers;
    private TripClient trips;
    private OutboxService outbox;
    private LedgerService service;
    private AuthUser user;
    private Context context;

    @BeforeEach
    void setUp() {
        expenses = mock(ExpenseRepository.class);
        settlements = mock(SettlementRepository.class);
        ledgers = mock(LedgerRepository.class);
        trips = mock(TripClient.class);
        outbox = mock(OutboxService.class);

        PlatformTransactionManager manager =
                new PlatformTransactionManager() {
                    @Override
                    public TransactionStatus getTransaction(
                            TransactionDefinition definition) {
                        return new SimpleTransactionStatus();
                    }

                    @Override
                    public void commit(TransactionStatus status) {}

                    @Override
                    public void rollback(TransactionStatus status) {}
                };

        service = new LedgerService(
                expenses, settlements, ledgers, trips,
                new TransactionTemplate(manager), outbox);

        user = mock(AuthUser.class);
        when(user.id()).thenReturn(payer);

        Member payerMember = new Member(
                payer, "payer@test.local", "Payer", TripClient.Role.EDITOR);
        Member receiverMember = new Member(
                receiver, "receiver@test.local", "Receiver", TripClient.Role.EDITOR);
        Member outsiderMember = new Member(
                outsider, "outsider@test.local", "Outsider", TripClient.Role.EDITOR);

        context = new Context(
                new TripInfo(tripId, "Test trip", "ACTIVE"),
                Map.of(
                        payer, payerMember,
                        receiver, receiverMember,
                        outsider, outsiderMember),
                payerMember);

        when(trips.context(tripId, user)).thenReturn(context);
        when(ledgers.lock(tripId)).thenReturn(Optional.of(
                mock(com.travexa.expense.domain.TripLedger.class)));
        when(expenses.findAllByTripId(tripId)).thenReturn(List.of());
        when(settlements.findByTripIdOrderByCreatedAtDesc(tripId))
                .thenReturn(List.of());
    }

    @Test
    void rejectsBlankIdempotencyKey() {
        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, receiver, "10.00"), " "));
        verifyNoInteractions(ledgers, settlements, outbox);
    }

    @Test
    void rejectsSelfSettlement() {
        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, payer, "10.00"), "key-1"));
        verifyNoInteractions(ledgers, settlements, outbox);
    }

    @Test
    void rejectsSettlementWhenPayerIsNotMember() {
        UUID unknown = UUID.randomUUID();

        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(unknown, receiver, "10.00"), "key-2"));

        verifyNoInteractions(ledgers, settlements, outbox);
    }

    @Test
    void rejectsPaymentWhenPayerHasNoOutstandingDebt() {
        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, receiver, "10.00"), "key-3"));

        verify(settlements, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void replaysExistingSettlementWithSameIdempotencyKey() {
        Settlement existing = new Settlement(
                tripId, payer, receiver, 1000L, "same-key", payer);

        when(settlements.findByTripIdAndIdempotencyKey(tripId, "same-key"))
                .thenReturn(Optional.of(existing));

        LedgerService.Outcome outcome = service.record(
                user, tripId,
                request(payer, receiver, "10.00"), "same-key");

        assertFalse(outcome.created());
        assertEquals(existing.getId(), outcome.body().id());
        verify(settlements, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void rejectsReusingIdempotencyKeyWithDifferentAmount() {
        Settlement existing = new Settlement(
                tripId, payer, receiver, 1000L, "same-key", payer);

        when(settlements.findByTripIdAndIdempotencyKey(tripId, "same-key"))
                .thenReturn(Optional.of(existing));

        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, receiver, "11.00"), "same-key"));

        verify(settlements, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void recordsValidSettlementAndPublishesOutboxEvent() {
        givenPayerOwesReceiver(100_000L);

        when(settlements.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LedgerService.Outcome outcome = service.record(
                user, tripId,
                request(payer, receiver, "1000.00"), "valid-payment");

        assertTrue(outcome.created());
        assertEquals(payer, outcome.body().fromUser());
        assertEquals(receiver, outcome.body().toUser());
        assertEquals(new BigDecimal("1000.00"), outcome.body().amount());

        verify(settlements).save(any(Settlement.class));
        verify(outbox, times(1)).publish(anyString(), eq(tripId.toString()), any());
    }

    @Test
    void rejectsOverpayment() {
        givenPayerOwesReceiver(100_000L);

        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, receiver, "99999.00"), "overpayment"));

        verify(settlements, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void rejectsEditorRecordingPaymentForOtherMembers() {
        Member payerMember = context.members().get(payer);
        Member receiverMember = context.members().get(receiver);
        Member outsiderMember = context.members().get(outsider);

        Context outsiderContext = new Context(
                context.trip(),
                context.members(),
                outsiderMember);

        when(user.id()).thenReturn(outsider);
        when(trips.context(tripId, user)).thenReturn(outsiderContext);

        givenPayerOwesReceiver(100_000L);

        assertThrows(ApiException.class, () ->
                service.record(user, tripId,
                        request(payer, receiver, "100.00"), "unauthorized"));

        verify(settlements, never()).save(any());
        verifyNoInteractions(outbox);
    }

    private void givenPayerOwesReceiver(long totalMinor) {
        Expense expense = new Expense(
                tripId, receiver, "Shared expense", totalMinor, receiver);

        expense.replaceSplits(Map.of(
                payer, totalMinor,
                receiver, 0L));

        when(expenses.findAllByTripId(tripId))
                .thenReturn(List.of(expense));
    }

    private SettlementRequest request(
            UUID from, UUID to, String amount) {
        return new SettlementRequest(from, to, new BigDecimal(amount));
    }
}
