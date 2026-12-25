package com.travexa.trip.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TripStatusTest {

    @Test
    void plannedCanMoveToOngoingOrCancelled() {
        assertThat(TripStatus.PLANNED.canMoveTo(TripStatus.ONGOING)).isTrue();
        assertThat(TripStatus.PLANNED.canMoveTo(TripStatus.CANCELLED)).isTrue();
        assertThat(TripStatus.PLANNED.canMoveTo(TripStatus.COMPLETED)).isFalse();
    }

    @Test
    void ongoingCanMoveToCompletedOrCancelled() {
        assertThat(TripStatus.ONGOING.canMoveTo(TripStatus.COMPLETED)).isTrue();
        assertThat(TripStatus.ONGOING.canMoveTo(TripStatus.CANCELLED)).isTrue();
        assertThat(TripStatus.ONGOING.canMoveTo(TripStatus.PLANNED)).isFalse();
    }

    @Test
    void completedAndCancelledAreTerminalStates() {
        for (TripStatus next : TripStatus.values()) {
            assertThat(TripStatus.COMPLETED.canMoveTo(next)).isFalse();
            assertThat(TripStatus.CANCELLED.canMoveTo(next)).isFalse();
        }
    }

    @Test
    void closedStatusIsIdentifiedCorrectly() {
        assertThat(TripStatus.PLANNED.isClosed()).isFalse();
        assertThat(TripStatus.ONGOING.isClosed()).isFalse();
        assertThat(TripStatus.COMPLETED.isClosed()).isTrue();
        assertThat(TripStatus.CANCELLED.isClosed()).isTrue();
    }
}