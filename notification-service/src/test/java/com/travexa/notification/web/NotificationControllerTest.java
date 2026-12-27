package com.travexa.notification.web;

import com.travexa.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService service;

    @InjectMocks
    private NotificationController controller;

    private Jwt jwt(UUID userId) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(userId.toString())
                .claim("email", "user@example.com")
                .claim("name", "Test User")
                .claim("roles", List.of("USER"))
                .build();
    }

    @Test
    void listsNotificationsForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        var pageable = PageRequest.of(0, 20);

        when(service.mine(userId, pageable))
                .thenReturn(new PageImpl<>(List.of()));

        var result = controller.mine(jwt(userId), pageable);

        assertEquals(0, result.getTotalElements());
        verify(service).mine(userId, pageable);
    }

    @Test
    void returnsUnreadCountForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();

        when(service.unreadCount(userId)).thenReturn(3L);

        var result = controller.unreadCount(jwt(userId));

        assertEquals(3L, result.unreadCount());
        verify(service).unreadCount(userId);
    }

    @Test
    void marksNotificationReadForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();

        controller.markRead(jwt(userId), notificationId);

        verify(service).markRead(userId, notificationId);
    }
}