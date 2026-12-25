package com.travexa.trip.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TripRoleTest {

    @Test
    void ownerHasAllPermissions() {
        assertThat(TripRole.OWNER.atLeast(TripRole.OWNER)).isTrue();
        assertThat(TripRole.OWNER.atLeast(TripRole.EDITOR)).isTrue();
        assertThat(TripRole.OWNER.atLeast(TripRole.VIEWER)).isTrue();
    }

    @Test
    void editorHasEditorAndViewerPermissions() {
        assertThat(TripRole.EDITOR.atLeast(TripRole.EDITOR)).isTrue();
        assertThat(TripRole.EDITOR.atLeast(TripRole.VIEWER)).isTrue();
        assertThat(TripRole.EDITOR.atLeast(TripRole.OWNER)).isFalse();
    }

    @Test
    void viewerHasOnlyViewerPermissions() {
        assertThat(TripRole.VIEWER.atLeast(TripRole.VIEWER)).isTrue();
        assertThat(TripRole.VIEWER.atLeast(TripRole.EDITOR)).isFalse();
        assertThat(TripRole.VIEWER.atLeast(TripRole.OWNER)).isFalse();
    }
}