package com.travexa.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import com.travexa.notification.domain.Notification;
import com.travexa.notification.repo.NotificationRepository;
import com.travexa.notification.service.NotificationService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(repository);
    }

    @Test
    void createsOneNotificationForEachValidRecipient() {
        UUID userId = UUID.randomUUID();

        DomainEvent event = DomainEvent.of(
                "INVITATION_CREATED",
                UUID.randomUUID(),
                "Goa 2027",
                UUID.randomUUID(),
                List.of(
                        new Recipient(userId, "riya@example.com", "Riya"),
                        new Recipient(null, "   ", "Invalid")
                ),
                Map.of(
                        "inviteToken", "TOKEN123",
                        "role", "EDITOR",
                        "invitedBy", "Aman"
                )
        );
        // DomainEvent.of generates its own event ID, so use that ID.
        when(repository.existsByEventIdAndRecipientEmailIgnoreCase(
                event.eventId(), "riya@example.com")).thenReturn(false);

        int created = service.handle(event);

        assertThat(created).isEqualTo(1);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(repository).save(captor.capture());

        Notification saved = captor.getValue();

        assertThat(saved.getEventId()).isEqualTo(event.eventId());
        assertThat(saved.getRecipientUserId()).isEqualTo(userId);
        assertThat(saved.getRecipientEmail()).isEqualTo("riya@example.com");
        assertThat(saved.getSubject()).contains("Aman").contains("Goa 2027");
        assertThat(saved.getBody()).contains("TOKEN123").contains("EDITOR");
    }

    @Test
    void repeatedEventDoesNotCreateDuplicateNotification() {
        DomainEvent event = DomainEvent.of(
                "INVITATION_CREATED",
                UUID.randomUUID(),
                "Goa",
                UUID.randomUUID(),
                List.of(new Recipient(
                        UUID.randomUUID(),
                        "riya@example.com",
                        "Riya")),
                Map.of("inviteToken", "TOKEN123")
        );

        when(repository.existsByEventIdAndRecipientEmailIgnoreCase(
                event.eventId(), "riya@example.com")).thenReturn(true);

        int created = service.handle(event);

        assertThat(created).isZero();
        verify(repository, never()).save(any(Notification.class));
    }

    @Test
    void nullRecipientsCreateNoNotifications() {
        DomainEvent event = new DomainEvent(
                UUID.randomUUID(),
                "TEST",
                java.time.Instant.now(),
                UUID.randomUUID(),
                "Goa",
                UUID.randomUUID(),
                null,
                Map.of()
        );

        assertThat(service.handle(event)).isZero();
        verifyNoInteractions(repository);
    }

    @Test
    void emptyRecipientsCreateNoNotifications() {
        DomainEvent event = DomainEvent.of(
                "TEST",
                UUID.randomUUID(),
                "Goa",
                UUID.randomUUID(),
                List.of(),
                Map.of()
        );

        assertThat(service.handle(event)).isZero();
        verifyNoInteractions(repository);
    }
}