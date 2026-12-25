package com.travexa.trip.domain;

public enum TripStatus {

    PLANNED,
    ONGOING,
    COMPLETED,
    CANCELLED;

    public boolean canMoveTo(TripStatus next) {
        return switch (this) {
            case PLANNED -> next == ONGOING || next == CANCELLED;
            case ONGOING -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public boolean isClosed() {
        return this == COMPLETED || this == CANCELLED;
    }
}