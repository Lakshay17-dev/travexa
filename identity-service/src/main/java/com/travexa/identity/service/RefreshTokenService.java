package com.travexa.identity.service;

import com.travexa.common.web.ApiException;
import com.travexa.identity.domain.RefreshToken;
import com.travexa.identity.repo.RefreshTokenRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record Rotation(UUID userId, String newToken) {
    }

    private final RefreshTokenRepository repo;
    private final long ttlDays;

    public RefreshTokenService(
            RefreshTokenRepository repo,
            @Value("${travexa.jwt.refresh-ttl-days:7}") long ttlDays
    ) {
        this.repo = repo;
        this.ttlDays = ttlDays;
    }

    @Transactional
    public String issue(UUID userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);

        String raw = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        repo.save(new RefreshToken(
                userId,
                hash(raw),
                Instant.now().plus(ttlDays, ChronoUnit.DAYS)
        ));

        return raw;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String raw) {
        RefreshToken stored = repo.findByTokenHash(hash(raw))
                .orElseThrow(() ->
                        ApiException.unauthorized("Invalid refresh token"));

        if (stored.isRevoked()) {
            repo.revokeAllForUser(stored.getUserId());

            throw ApiException.unauthorized(
                    "Refresh token reuse detected; please log in again"
            );
        }

        if (stored.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("Refresh token expired");
        }

        stored.setRevoked(true);

        return new Rotation(
                stored.getUserId(),
                issue(stored.getUserId())
        );
    }

    @Transactional
    public void revoke(String raw) {
        repo.findByTokenHash(hash(raw))
                .ifPresent(token -> token.setRevoked(true));
    }

    @Transactional
    public void revokeAll(UUID userId) {
        repo.revokeAllForUser(userId);
    }

    public static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
