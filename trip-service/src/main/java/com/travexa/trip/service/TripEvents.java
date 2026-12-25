package com.travexa.trip.service;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import com.travexa.common.event.Topics;
import com.travexa.outbox.OutboxService;
import com.travexa.trip.domain.Trip;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class TripEvents {

    private final OutboxService outbox;

    public TripEvents(OutboxService outbox) {
        this.outbox = outbox;
    }

    /**
     * Must be called inside a transaction.
     * The message key is the trip ID, so events of one trip stay in order.
     */
    public void publish(
            String type,
            Trip trip,
            UUID actorId,
            List<Recipient> recipients,
            Map<String, String> data
    ) {
        DomainEvent event = DomainEvent.of(
                type,
                trip.getId(),
                trip.getName(),
                actorId,
                recipients,
                data
        );

        outbox.publish(
                Topics.TRIP_EVENTS,
                trip.getId().toString(),
                event
        );
    }
}