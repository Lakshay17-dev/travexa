package com.travexa.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travexa.notification.domain.Notification;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationRulesTest {

    @Test
    void failedMailBacksOffThenGoesDead() {
        Notification notification = new Notification(
                UUID.randomUUID(),
                "TEST",
                null,
                "a@example.com",
                "Subject",
                "Body");

        for (int attempt = 1; attempt < 5; attempt++) {
            notification.markFailed("smtp down", 5);

            assertThat(notification.getStatus())
                    .isEqualTo(Notification.Status.FAILED);
            assertThat(notification.getAttempts()).isEqualTo(attempt);
        }

        notification.markFailed("smtp down", 5);

        assertThat(notification.getStatus())
                .isEqualTo(Notification.Status.DEAD);
        assertThat(notification.getAttempts()).isEqualTo(5);
    }

    @Test
    void successfulSendIsRecorded() {
        Notification notification = new Notification(
                UUID.randomUUID(),
                "TEST",
                null,
                "a@example.com",
                "Subject",
                "Body");

        notification.markSent();

        assertThat(notification.getStatus())
                .isEqualTo(Notification.Status.SENT);
        assertThat(notification.getAttempts()).isEqualTo(1);
        assertThat(notification.getSentAt()).isNotNull();
        assertThat(notification.getLastError()).isNull();
    }

    @Test
    void errorMessageIsLimitedTo500Characters() {
        Notification notification = new Notification(
                UUID.randomUUID(),
                "TEST",
                null,
                "a@example.com",
                "Subject",
                "Body");

        notification.markFailed("x".repeat(600), 5);

        assertThat(notification.getLastError()).hasSize(500);
    }

    @Test
    void sentNotificationCannotBeRetried() {
        Notification notification = new Notification(
                UUID.randomUUID(),
                "TEST",
                null,
                "a@example.com",
                "Subject",
                "Body");

        notification.markSent();

        assertThatThrownBy(() -> notification.markFailed("smtp down", 5))
                .isInstanceOf(IllegalStateException.class);
    }
}