package com.travexa.notification.messaging;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Topics;
import com.travexa.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventConsumer {

    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);

    private final NotificationService notificationService;
    private final JsonMapper jsonMapper;

    public EventConsumer(
            NotificationService notificationService,
            JsonMapper jsonMapper) {
        this.notificationService = notificationService;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = {
            Topics.TRIP_EVENTS,
            Topics.EXPENSE_EVENTS
    })
    public void onMessage(String payload) {
        DomainEvent event = jsonMapper.readValue(payload, DomainEvent.class);

        int created = notificationService.handle(event);

        log.info(
                "Processed event {} ({}): created {} notification(s)",
                event.eventId(),
                event.type(),
                created
        );
    }
}