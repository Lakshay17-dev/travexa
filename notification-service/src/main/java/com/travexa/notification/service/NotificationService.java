package com.travexa.notification.service;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import com.travexa.common.web.ApiException;
import com.travexa.notification.domain.Notification;
import com.travexa.notification.repo.NotificationRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Creates one notification per valid recipient.
     * Repeated event delivery does not create duplicate rows.
     */
    @Transactional
    public int handle(DomainEvent event) {
        if (event == null || event.recipients() == null
                || event.recipients().isEmpty()) {
            return 0;
        }

        MessageTemplates.Message message = MessageTemplates.render(event);
        int created = 0;

        for (Recipient recipient : event.recipients()) {
            if (recipient == null || recipient.email() == null
                    || recipient.email().isBlank()) {
                continue;
            }

            String email = recipient.email()
                    .trim()
                    .toLowerCase(Locale.ROOT);

            if (repository.existsByEventIdAndRecipientEmailIgnoreCase(
                    event.eventId(), email)) {
                continue;
            }

            repository.save(new Notification(
                    event.eventId(),
                    event.type(),
                    recipient.userId(),
                    email,
                    message.subject(),
                    message.body()
            ));

            created++;
        }

        return created;
    }

    @Transactional(readOnly = true)
    public Page<Notification> mine(UUID userId, Pageable pageable) {
        return repository.findByRecipientUserId(userId, pageable);
    }

    @Transactional(readOnly = true)
    public long unread(UUID userId) {
        return repository.countByRecipientUserIdAndReadFalse(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return repository.countByRecipientUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        repository.findByIdAndRecipientUserId(notificationId, userId)
                .orElseThrow(() -> ApiException.notFound(
                        "Notification not found"))
                .markRead();
    }
}