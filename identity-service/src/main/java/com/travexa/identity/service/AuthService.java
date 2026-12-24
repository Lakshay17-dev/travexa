package com.travexa.identity.service;

import com.travexa.common.web.ApiException;
import com.travexa.identity.domain.Role;
import com.travexa.identity.domain.User;
import com.travexa.identity.repo.UserRepository;
import com.travexa.identity.web.Dtos.*;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final LoginRateLimiter limiter;
    private final String dummyHash;

    public AuthService(
            UserRepository users,
            PasswordEncoder encoder,
            JwtService jwt,
            RefreshTokenService refreshTokens,
            LoginRateLimiter limiter
    ) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.limiter = limiter;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (users.existsByEmail(email)) {
            throw ApiException.conflict("Email already registered");
        }

        User saved = users.save(new User(
                email,
                encoder.encode(request.password()),
                request.fullName().trim(),
                Role.USER
        ));

        return UserResponse.from(saved);
    }

    @Transactional
    public TokenResponse login(LoginRequest request, String clientIp) {
        String email = request.email().trim().toLowerCase();
        String key = clientIp + "|" + email;

        limiter.check(key);

        User user = users.findByEmail(email).orElse(null);

        if (user == null) {
            encoder.matches(request.password(), dummyHash);
            throw ApiException.unauthorized("Invalid email or password");
        }

        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }

        if (!user.isEnabled()) {
            throw ApiException.forbidden("Account disabled");
        }

        limiter.reset(key);

        return tokensFor(user, refreshTokens.issue(user.getId()));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshTokenService.Rotation rotation =
                refreshTokens.rotate(rawRefreshToken);

        User user = users.findById(rotation.userId())
                .orElseThrow(() ->
                        ApiException.unauthorized("User no longer exists"));

        if (!user.isEnabled()) {
            throw ApiException.forbidden("Account disabled");
        }

        return tokensFor(user, rotation.newToken());
    }

    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    @Transactional
    public void changePassword(
            UUID userId,
            ChangePasswordRequest request
    ) {
        User user = users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        if (!encoder.matches(
                request.oldPassword(),
                user.getPasswordHash()
        )) {
            throw ApiException.badRequest("Old password is incorrect");
        }

        user.setPasswordHash(encoder.encode(request.newPassword()));
        refreshTokens.revokeAll(userId);
    }

    private TokenResponse tokensFor(User user, String refreshToken) {
        return new TokenResponse(
                jwt.createAccessToken(user),
                refreshToken,
                "Bearer",
                jwt.ttlSeconds()
        );
    }
}
