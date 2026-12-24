package com.travexa.identity.service;

import com.travexa.common.web.ApiException;
import com.travexa.identity.domain.RefreshToken;
import com.travexa.identity.repo.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository repo;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repo, 7);
    }

    @Test
    void issueShouldGenerateAndStoreHashedToken() {
        UUID userId = UUID.randomUUID();

        String rawToken = service.issue(userId);

        assertNotNull(rawToken);
        assertEquals(43, rawToken.length());

        var captor = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(repo).save(captor.capture());

        RefreshToken saved = captor.getValue();
        assertEquals(userId, saved.getUserId());
        assertNotEquals(rawToken, saved.getTokenHash());
        assertTrue(saved.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void rotateShouldRevokeOldTokenAndIssueNewToken() {
        UUID userId = UUID.randomUUID();
        String rawToken = "valid-refresh-token";

        RefreshToken stored = new RefreshToken(
                userId,
                RefreshTokenService.hash(rawToken),
                Instant.now().plusSeconds(3600)
        );

        when(repo.findByTokenHash(RefreshTokenService.hash(rawToken)))
                .thenReturn(Optional.of(stored));

        RefreshTokenService.Rotation rotation = service.rotate(rawToken);

        assertEquals(userId, rotation.userId());
        assertNotNull(rotation.newToken());
        assertNotEquals(rawToken, rotation.newToken());
        assertTrue(stored.isRevoked());

        verify(repo).save(any(RefreshToken.class));
    }

    @Test
    void rotateShouldRejectInvalidToken() {
        when(repo.findByTokenHash(any()))
                .thenReturn(Optional.empty());

        assertThrows(ApiException.class,
                () -> service.rotate("invalid-token"));

        verify(repo, never()).save(any());
    }

    @Test
    void rotateShouldRejectExpiredToken() {
        String rawToken = "expired-refresh-token";

        RefreshToken stored = new RefreshToken(
                UUID.randomUUID(),
                RefreshTokenService.hash(rawToken),
                Instant.now().minusSeconds(60)
        );

        when(repo.findByTokenHash(RefreshTokenService.hash(rawToken)))
                .thenReturn(Optional.of(stored));

        assertThrows(ApiException.class,
                () -> service.rotate(rawToken));

        verify(repo, never()).save(any());
    }

    @Test
    void rotateShouldRevokeAllTokensWhenRevokedTokenIsReused() {
        UUID userId = UUID.randomUUID();
        String rawToken = "reused-refresh-token";

        RefreshToken stored = new RefreshToken(
                userId,
                RefreshTokenService.hash(rawToken),
                Instant.now().plusSeconds(3600)
        );
        stored.setRevoked(true);

        when(repo.findByTokenHash(RefreshTokenService.hash(rawToken)))
                .thenReturn(Optional.of(stored));

        assertThrows(ApiException.class,
                () -> service.rotate(rawToken));

        verify(repo).revokeAllForUser(userId);
        verify(repo, never()).save(any());
    }
}
