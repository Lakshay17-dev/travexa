package com.travexa.notification.web;

import com.travexa.common.security.AuthUser;
import com.travexa.notification.domain.Notification;
import com.travexa.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Page<NotificationResponse> mine(
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "createdAt",
                    direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable
    ) {
        return service.mine(AuthUser.from(jwt).id(), pageable)
                .map(NotificationResponse::from);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(
            @AuthenticationPrincipal Jwt jwt
    ) {
        long count = service.unreadCount(AuthUser.from(jwt).id());
        return new UnreadCountResponse(count);
    }

    @PatchMapping("/{notificationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID notificationId
    ) {
        service.markRead(AuthUser.from(jwt).id(), notificationId);
    }

    public record UnreadCountResponse(long unreadCount) {}

    public record NotificationResponse(
            UUID id,
            UUID eventId,
            String eventType,
            String subject,
            String body,
            Notification.Status status,
            boolean read,
            Instant createdAt,
            Instant sentAt
    ) {
        static NotificationResponse from(Notification notification) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getEventId(),
                    notification.getEventType(),
                    notification.getSubject(),
                    notification.getBody(),
                    notification.getStatus(),
                    notification.isRead(),
                    notification.getCreatedAt(),
                    notification.getSentAt()
            );
        }
    }
}