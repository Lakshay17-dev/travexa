package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.Invitation;
import com.travexa.trip.domain.InvitationStatus;
import com.travexa.trip.domain.Trip;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.InvitationRepository;
import com.travexa.trip.repository.TripMemberRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private InvitationRepository invitations;

    @Mock
    private TripMemberRepository members;

    @Mock
    private TripAccessService access;

    @Mock
    private TripEvents events;

    private InvitationService service;

    private AuthUser owner;

    private AuthUser invitee;

    private UUID tripId;

    private Trip trip;

    @BeforeEach
    void setUp() {
        service = new InvitationService(
                invitations,
                members,
                access,
                events,
                7
        );

        tripId = UUID.randomUUID();

        owner = new AuthUser(
                UUID.randomUUID(),
                "owner@example.com",
                "Trip Owner",
                List.of("USER"),
                "owner-token"
        );

        invitee = new AuthUser(
                UUID.randomUUID(),
                "guest@example.com",
                "Trip Guest",
                List.of("USER"),
                "guest-token"
        );

        trip = new Trip(
                "Japan Trip",
                "Tokyo",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 20),
                owner.id()
        );
    }

    @Test
    void inviteShouldCreateInvitationAndPublishEvent() {
        when(access.requireTrip(tripId)).thenReturn(trip);

        when(members.existsByTripIdAndEmailIgnoreCase(
                tripId,
                "guest@example.com"
        )).thenReturn(false);

        when(invitations.findByTripIdAndEmailIgnoreCaseAndStatus(
                tripId,
                "guest@example.com",
                InvitationStatus.PENDING
        )).thenReturn(Optional.empty());

        when(invitations.save(any(Invitation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.invite(
                owner,
                tripId,
                "  GUEST@example.com ",
                TripRole.EDITOR
        );

        assertThat(response.email()).isEqualTo("guest@example.com");
        assertThat(response.role()).isEqualTo(TripRole.EDITOR);
        assertThat(response.status()).isEqualTo(InvitationStatus.PENDING);
        assertThat(response.expiresAt()).isAfter(Instant.now());

        ArgumentCaptor<Invitation> invitationCaptor =
                ArgumentCaptor.forClass(Invitation.class);

        verify(invitations).save(invitationCaptor.capture());

        Invitation saved = invitationCaptor.getValue();

        assertThat(saved.getTokenHash()).hasSize(64);
        assertThat(saved.getTokenHash()).doesNotContain("guest@example.com");

        verify(events).publish(
                eq("INVITATION_CREATED"),
                eq(trip),
                eq(owner.id()),
                anyList(),
                anyMap()
        );
    }

    @Test
    void inviteShouldIncludeRawTokenOnlyInPublishedEvent() {
        when(access.requireTrip(tripId)).thenReturn(trip);

        when(members.existsByTripIdAndEmailIgnoreCase(
                tripId,
                "guest@example.com"
        )).thenReturn(false);

        when(invitations.findByTripIdAndEmailIgnoreCaseAndStatus(
                tripId,
                "guest@example.com",
                InvitationStatus.PENDING
        )).thenReturn(Optional.empty());

        when(invitations.save(any(Invitation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.invite(owner, tripId, "guest@example.com", TripRole.VIEWER);

        ArgumentCaptor<Invitation> invitationCaptor =
                ArgumentCaptor.forClass(Invitation.class);

        ArgumentCaptor<Map<String, String>> dataCaptor =
                ArgumentCaptor.forClass(Map.class);

        verify(invitations).save(invitationCaptor.capture());

        verify(events).publish(
                eq("INVITATION_CREATED"),
                eq(trip),
                eq(owner.id()),
                anyList(),
                dataCaptor.capture()
        );

        String rawToken = dataCaptor.getValue().get("inviteToken");

        assertThat(rawToken).isNotBlank();
        assertThat(rawToken).hasSizeGreaterThan(40);
        assertThat(invitationCaptor.getValue().getTokenHash())
                .isEqualTo(sha256(rawToken));
        assertThat(invitationCaptor.getValue().getTokenHash())
                .isNotEqualTo(rawToken);
    }

    @Test
    void inviteShouldRejectOwnerRole() {
        when(access.requireTrip(tripId)).thenReturn(trip);

        assertThatThrownBy(() -> service.invite(
                owner,
                tripId,
                "guest@example.com",
                TripRole.OWNER
        ))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invite as EDITOR or VIEWER");

        verify(invitations, never()).save(any(Invitation.class));
        verify(events, never()).publish(
                any(), any(), any(), anyList(), anyMap()
        );
    }

    @Test
    void inviteShouldRejectExistingMember() {
        when(access.requireTrip(tripId)).thenReturn(trip);

        when(members.existsByTripIdAndEmailIgnoreCase(
                tripId,
                "guest@example.com"
        )).thenReturn(true);

        assertThatThrownBy(() -> service.invite(
                owner,
                tripId,
                "guest@example.com",
                TripRole.VIEWER
        ))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already a trip member");

        verify(invitations, never()).save(any(Invitation.class));
    }

    @Test
    void inviteShouldRejectDuplicatePendingInvitation() {
        when(access.requireTrip(tripId)).thenReturn(trip);

        when(members.existsByTripIdAndEmailIgnoreCase(
                tripId,
                "guest@example.com"
        )).thenReturn(false);

        when(invitations.findByTripIdAndEmailIgnoreCaseAndStatus(
                tripId,
                "guest@example.com",
                InvitationStatus.PENDING
        )).thenReturn(Optional.of(new Invitation(
                tripId,
                "guest@example.com",
                TripRole.VIEWER,
                sha256("existing-token"),
                owner.id(),
                Instant.now().plusSeconds(3600)
        )));

        assertThatThrownBy(() -> service.invite(
                owner,
                tripId,
                "guest@example.com",
                TripRole.EDITOR
        ))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("pending invitation");

        verify(invitations, never()).save(any(Invitation.class));
    }

    @Test
    void inviteShouldRequireOwnerRole() {
        when(access.requireRole(tripId, invitee.id(), TripRole.OWNER))
                .thenThrow(ApiException.forbidden("Not allowed"));

        assertThatThrownBy(() -> service.invite(
                invitee,
                tripId,
                "another@example.com",
                TripRole.VIEWER
        ))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Not allowed");

        verify(access, never()).requireTrip(tripId);
        verify(invitations, never()).save(any(Invitation.class));
    }

    @Test
    void acceptShouldRejectInvalidToken() {
        when(invitations.findByTokenHash(sha256("invalid-token")))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(invitee, "invalid-token"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invitation not found");

        verify(members, never()).save(any(TripMember.class));
    }

    @Test
    void acceptShouldRejectDifferentEmail() {
        Invitation invitation = new Invitation(
                tripId,
                "someone-else@example.com",
                TripRole.VIEWER,
                sha256("valid-token"),
                owner.id(),
                Instant.now().plusSeconds(3600)
        );

        when(invitations.findByTokenHash(sha256("valid-token")))
                .thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(invitee, "valid-token"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("different email");

        verify(members, never()).save(any(TripMember.class));
    }

    @Test
    void acceptShouldRejectExpiredInvitation() {
        Invitation invitation = new Invitation(
                tripId,
                invitee.email(),
                TripRole.VIEWER,
                sha256("expired-token"),
                owner.id(),
                Instant.now().minusSeconds(60)
        );

        when(invitations.findByTokenHash(sha256("expired-token")))
                .thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(invitee, "expired-token"))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(
                        ((ApiException) exception).getStatus()
                ).isEqualTo(HttpStatus.GONE));

        verify(members, never()).save(any(TripMember.class));
    }

    @Test
    void acceptShouldAddMemberAndPublishEvent() {
        Invitation invitation = new Invitation(
                trip.getId(),
                invitee.email(),
                TripRole.EDITOR,
                sha256("valid-token"),
                owner.id(),
                Instant.now().plusSeconds(3600)
        );

        TripMember ownerMember = new TripMember(
                tripId,
                owner.id(),
                owner.email(),
                owner.name(),
                TripRole.OWNER
        );

        when(invitations.findByTokenHash(sha256("valid-token")))
                .thenReturn(Optional.of(invitation));

        when(access.requireTrip(trip.getId())).thenReturn(trip);

        when(members.existsByTripIdAndUserId(trip.getId(), invitee.id()))
                .thenReturn(false);

        when(members.save(any(TripMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(members.findByTripIdAndRole(trip.getId(), TripRole.OWNER))
                .thenReturn(List.of(ownerMember));

        service.accept(invitee, "valid-token");

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);

        ArgumentCaptor<TripMember> memberCaptor =
                ArgumentCaptor.forClass(TripMember.class);

        verify(members).save(memberCaptor.capture());

        assertThat(memberCaptor.getValue().getUserId()).isEqualTo(invitee.id());
        assertThat(memberCaptor.getValue().getEmail()).isEqualTo(invitee.email());
        assertThat(memberCaptor.getValue().getRole()).isEqualTo(TripRole.EDITOR);

        verify(events).publish(
                eq("MEMBER_JOINED"),
                eq(trip),
                eq(invitee.id()),
                anyList(),
                anyMap()
        );
    }

    @Test
    void acceptShouldRejectAlreadyUsedInvitation() {
        Invitation invitation = new Invitation(
                tripId,
                invitee.email(),
                TripRole.VIEWER,
                sha256("used-token"),
                owner.id(),
                Instant.now().plusSeconds(3600)
        );

        invitation.accept();

        when(invitations.findByTokenHash(sha256("used-token")))
                .thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(invitee, "used-token"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been used");

        verify(members, never()).save(any(TripMember.class));
    }

    @Test
    void rejectShouldUpdateInvitationStatus() {
        Invitation invitation = new Invitation(
                tripId,
                invitee.email(),
                TripRole.VIEWER,
                sha256("reject-token"),
                owner.id(),
                Instant.now().plusSeconds(3600)
        );

        when(invitations.findByTokenHash(sha256("reject-token")))
                .thenReturn(Optional.of(invitation));

        service.reject(invitee, "reject-token");

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.REJECTED);
    }

    private static String sha256(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}