package com.travexa.common.event;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DomainEventTest {

    @Test
    void shouldCreateDomainEventWithGeneratedIdAndTimestamp() {
        UUID tripId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();

        DomainEvent event = DomainEvent.of(
                "TRIP_CREATED",
                tripId,
                "Goa Trip",
                actorId,
                List.of(),
                Map.of("destination", "Goa")
        );

        assertNotNull(event.eventId());
        assertNotNull(event.occurredAt());
        assertEquals("TRIP_CREATED", event.type());
        assertEquals(tripId, event.tripId());
        assertEquals(actorId, event.actorId());
    }
}
