package com.travexa.outbox;

import com.travexa.common.event.DomainEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OutboxService {

    private final JdbcClient jdbc;
    private final JsonMapper mapper;

    public OutboxService(JdbcClient jdbc, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(String topic, String key, DomainEvent event) {

        String payload = mapper.writeValueAsString(event);

        jdbc.sql("""
                INSERT INTO outbox_events (id, topic, message_key, payload)
                VALUES (:id, :topic, :key, :payload)
                """)
                .param("id", event.eventId())
                .param("topic", topic)
                .param("key", key)
                .param("payload", payload)
                .update();
    }
}