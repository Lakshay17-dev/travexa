package com.travexa.common.event;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DomainEvent(
        UUID eventId,
        String type,
        Instant occurredAt,
        UUID tripId,
        String tripName,
        UUID actorId,
        List<Recipient> recipients,
        Map<String, String> data
) {
    public static DomainEvent of(
            String type,
            UUID tripId,
            String tripName,
            UUID actorId,
            List<Recipient> recipients,
            Map<String, String> data
    ) {
        return new DomainEvent(
                UUID.randomUUID(),
                type,
                Instant.now(),
                tripId,
                tripName,
                actorId,
                recipients,
                data
        );
    }
}
