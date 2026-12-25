package com.travexa.trip.domain;

public enum TripRole {

    VIEWER,
    EDITOR,
    OWNER;

    public boolean atLeast(TripRole minimumRole) {
        return this.ordinal() >= minimumRole.ordinal();
    }
}