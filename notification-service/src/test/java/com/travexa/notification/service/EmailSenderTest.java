package com.travexa.notification.service;

import com.travexa.notification.domain.Notification;
import com.travexa.notification.repo.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailSenderTest {

    @Mock
    private NotificationRepository repository;

    @Mock
    private JavaMailSender mailSender;

    private EmailSender sender;

    @BeforeEach
    void setUp() {
        sender = new EmailSender(
                repository,
                mailSender,
                "no-reply@travexa.local",
                5
        );
    }

    private Notification notification() {
        return new Notification(
                UUID.randomUUID(),
                "INVITATION_CREATED",
                UUID.randomUUID(),
                "recipient@example.com",
                "Trip invitation",
                "You have been invited to a trip."
        );
    }

    @Test
    void sendsEmailAndMarksNotificationSent() {
        Notification notification = notification();

        when(repository.findDue(
                anyList(),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(notification));

        sender.sendPendingEmails();

        verify(mailSender).send(any(SimpleMailMessage.class));
        verify(repository).save(notification);

        assertEquals(Notification.Status.SENT, notification.getStatus());
        assertEquals(1, notification.getAttempts());
    }

    @Test
    void marksNotificationFailedWhenEmailSendingFails() {
        Notification notification = notification();

        when(repository.findDue(
                anyList(),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(notification));

        doThrow(new RuntimeException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        sender.sendPendingEmails();

        verify(mailSender).send(any(SimpleMailMessage.class));
        verify(repository).save(notification);

        assertEquals(Notification.Status.FAILED, notification.getStatus());
        assertEquals(1, notification.getAttempts());
    }
}