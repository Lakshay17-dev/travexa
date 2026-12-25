package com.travexa.outbox;

import com.travexa.common.event.DomainEvent;
import com.travexa.common.event.Recipient;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OutboxServiceTest {

    @Test
    void publishRequiresAnExistingTransaction() throws Exception {
        Transactional annotation = OutboxService.class
                .getMethod("publish", String.class, String.class, DomainEvent.class)
                .getAnnotation(Transactional.class);

        assertEquals(Propagation.MANDATORY, annotation.propagation());
    }

    @Test
    void publishInsertsSerializedEventIntoDatabase() throws Exception {
        JdbcClient jdbc = mock(JdbcClient.class);
        JdbcClient.StatementSpec statement = mock(JdbcClient.StatementSpec.class);

        when(jdbc.sql(anyString())).thenReturn(statement);
        when(statement.param(anyString(), any())).thenReturn(statement);
        when(statement.update()).thenReturn(1);

        JsonMapper mapper = JsonMapper.builder().build();
        OutboxService service = new OutboxService(jdbc, mapper);

        DomainEvent event = DomainEvent.of(
                "TRIP_CREATED",
                UUID.randomUUID(),
                "Test Trip",
                UUID.randomUUID(),
                List.of(new Recipient(UUID.randomUUID(), "test@example.com", "Test User")),
                Map.of("description", "Test event")
        );

        service.publish("trip-events", event.tripId().toString(), event);

        verify(jdbc).sql(contains("INSERT INTO outbox_events"));
        verify(statement).update();
    }
}