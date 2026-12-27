package com.travexa.notification.service;

import com.travexa.notification.domain.Notification;
import com.travexa.notification.repo.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final NotificationRepository repository;
    private final JavaMailSender mailSender;
    private final String from;
    private final int maxAttempts;

    public EmailSender(
            NotificationRepository repository,
            JavaMailSender mailSender,
            @Value("${travexa.mail.from:no-reply@travexa.local}") String from,
            @Value("${travexa.mail.max-attempts:5}") int maxAttempts) {
        this.repository = repository;
        this.mailSender = mailSender;
        this.from = from;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${travexa.mail.poll-ms:3000}")
    public void sendPendingEmails() {
        List<Notification> dueNotifications = repository.findDue(
                List.of(Notification.Status.PENDING, Notification.Status.FAILED),
                Instant.now(),
                PageRequest.of(0, 20)
        );

        for (Notification notification : dueNotifications) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(notification.getRecipientEmail());
                message.setSubject(notification.getSubject());
                message.setText(notification.getBody());

                mailSender.send(message);

                notification.markSent();
                repository.save(notification);

                log.info("Email sent for notification {}", notification.getId());
            } catch (Exception exception) {
                notification.markFailed(exception.getMessage(), maxAttempts);
                repository.save(notification);

                log.warn(
                        "Email delivery failed for notification {}. Status: {}, attempt: {}",
                        notification.getId(),
                        notification.getStatus(),
                        notification.getAttempts()
                );
            }
        }
    }
}