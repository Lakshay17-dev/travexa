package com.travexa.trip.service;

import com.travexa.common.event.Recipient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Invitation;
import com.travexa.trip.domain.InvitationStatus;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.InvitationRepository;
import com.travexa.trip.repository.TripMemberRepository;
import com.travexa.trip.web.InvitationDtos.InvitationResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class InvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final InvitationRepository invitations;
    private final TripMemberRepository members;
    private final TripAccessService access;
    private final TripEvents events;
    private final long ttlDays;

    public InvitationService(
            InvitationRepository invitations,
            TripMemberRepository members,
            TripAccessService access,
            TripEvents events,
            @Value("${travexa.invitation.ttl-days:7}") long ttlDays
    ) {
        this.invitations = invitations;
        this.members = members;
        this.access = access;
        this.events = events;
        this.ttlDays = ttlDays;
    }

    @Transactional
    public InvitationResponse invite(
            AuthUser user,
            UUID tripId,
            String emailRaw,
            TripRole role
    ) {
        access.requireRole(tripId, user.id(), TripRole.OWNER);

        Trip trip = access.requireTrip(tripId);

        if (trip.getStatus().isClosed()) {
            throw ApiException.conflict("A closed trip cannot receive invitations");
        }

        if (role == TripRole.OWNER) {
            throw ApiException.badRequest("Invite as EDITOR or VIEWER");
        }

        String email = normalizeEmail(emailRaw);

        if (members.existsByTripIdAndEmailIgnoreCase(tripId, email)) {
            throw ApiException.conflict("This person is already a trip member");
        }

        if (invitations.findByTripIdAndEmailIgnoreCaseAndStatus(
                tripId, email, InvitationStatus.PENDING
        ).isPresent()) {
            throw ApiException.conflict("A pending invitation already exists");
        }

        if (ttlDays <= 0) {
            throw new IllegalStateException("Invitation TTL must be positive");
        }

        String rawToken = generateToken();

        Invitation invitation = invitations.save(new Invitation(
                tripId,
                email,
                role,
                sha256(rawToken),
                user.id(),
                Instant.now().plus(ttlDays, ChronoUnit.DAYS)
        ));

        events.publish(
                "INVITATION_CREATED",
                trip,
                user.id(),
                List.of(new Recipient(null, email, email)),
                Map.of(
                        "inviteToken", rawToken,
                        "role", role.name(),
                        "invitedBy", user.name(),
                        "expiresInDays", String.valueOf(ttlDays)
                )
        );

        return InvitationResponse.of(invitation);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> list(AuthUser user, UUID tripId) {
        access.requireRole(tripId, user.id(), TripRole.OWNER);

        return invitations.findByTripIdOrderByCreatedAtDesc(tripId)
                .stream()
                .map(InvitationResponse::of)
                .toList();
    }

    @Transactional
    public void accept(AuthUser user, String rawToken) {
        Invitation invitation = loadUsable(user, rawToken);
        Trip trip = access.requireTrip(invitation.getTripId());

        if (members.existsByTripIdAndUserId(trip.getId(), user.id())) {
            throw ApiException.conflict("You are already a member of this trip");
        }

        members.save(new TripMember(
                trip.getId(),
                user.id(),
                user.email(),
                user.name(),
                invitation.getRole()
        ));

        invitation.accept();

        List<Recipient> owners = members
                .findByTripIdAndRole(trip.getId(), TripRole.OWNER)
                .stream()
                .filter(member -> !member.getUserId().equals(user.id()))
                .map(member -> new Recipient(
                        member.getUserId(),
                        member.getEmail(),
                        member.getFullName()
                ))
                .toList();

        events.publish(
                "MEMBER_JOINED",
                trip,
                user.id(),
                owners,
                Map.of(
                        "memberName", user.name(),
                        "role", invitation.getRole().name()
                )
        );
    }

    @Transactional
    public void reject(AuthUser user, String rawToken) {
        Invitation invitation = loadUsable(user, rawToken);
        invitation.reject();
    }

    private Invitation loadUsable(AuthUser user, String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiException.badRequest("Invitation token is required");
        }

        Invitation invitation = invitations.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> ApiException.notFound("Invitation not found"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw ApiException.conflict("This invitation has already been used");
        }

        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.GONE, "Invitation has expired");
        }

        if (user.email() == null
                || !normalizeEmail(user.email()).equals(invitation.getEmail())) {
            throw ApiException.forbidden(
                    "This invitation belongs to a different email address"
            );
        }

        return invitation;
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw ApiException.badRequest("Email is required");
        }

        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    static String sha256(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
