package com.travexa.trip.service;

import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.TripMember;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.TripMemberRepository;
import com.travexa.trip.repository.TripRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripAccessServiceTest {

    @Mock
    private TripRepository trips;

    @Mock
    private TripMemberRepository members;

    private TripAccessService access;

    private UUID tripId;
    private UUID ownerId;
    private UUID editorId;
    private UUID viewerId;
    private UUID strangerId;

    @BeforeEach
    void setUp() {
        access = new TripAccessService(trips, members);

        tripId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        editorId = UUID.randomUUID();
        viewerId = UUID.randomUUID();
        strangerId = UUID.randomUUID();
    }

    @Test
    void strangerShouldReceiveNotFound() {
        when(members.findByTripIdAndUserId(tripId, strangerId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                access.requireRole(tripId, strangerId, TripRole.VIEWER))
                .isInstanceOf(ApiException.class)
                .hasMessage("Trip not found")
                .extracting("status")
                .isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @Test
    void viewerShouldNotHaveEditorPermission() {
        TripMember viewer = new TripMember(
                tripId, viewerId, "viewer@example.com",
                "Viewer", TripRole.VIEWER
        );

        when(members.findByTripIdAndUserId(tripId, viewerId))
                .thenReturn(Optional.of(viewer));

        assertThatThrownBy(() ->
                access.requireRole(tripId, viewerId, TripRole.EDITOR))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("permission")
                .extracting("status")
                .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
    }

    @Test
    void editorShouldHaveViewerPermission() {
        TripMember editor = new TripMember(
                tripId, editorId, "editor@example.com",
                "Editor", TripRole.EDITOR
        );

        when(members.findByTripIdAndUserId(tripId, editorId))
                .thenReturn(Optional.of(editor));

        TripMember result =
                access.requireRole(tripId, editorId, TripRole.VIEWER);

        assertThat(result.getRole()).isEqualTo(TripRole.EDITOR);
    }

    @Test
    void ownerShouldHaveOwnerPermission() {
        TripMember owner = new TripMember(
                tripId, ownerId, "owner@example.com",
                "Owner", TripRole.OWNER
        );

        when(members.findByTripIdAndUserId(tripId, ownerId))
                .thenReturn(Optional.of(owner));

        TripMember result =
                access.requireRole(tripId, ownerId, TripRole.OWNER);

        assertThat(result.getRole()).isEqualTo(TripRole.OWNER);
    }
}