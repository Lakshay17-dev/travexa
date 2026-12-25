package com.travexa.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OutboxRelayTest {

    private JdbcClient jdbc;
    private JdbcClient.StatementSpec statement;
    private JdbcClient.MappedQuerySpec<Object> query;
    private KafkaTemplate<String, String> kafka;
    private OutboxRelay relay;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcClient.class);
        statement = mock(JdbcClient.StatementSpec.class);
        query = mock(JdbcClient.MappedQuerySpec.class);
        kafka = mock(KafkaTemplate.class);

        when(jdbc.sql(anyString())).thenReturn(statement);
        when(statement.param(anyString(), any())).thenReturn(statement);
        when(statement.query(any(RowMapper.class))).thenReturn(query);

        relay = new OutboxRelay(jdbc, kafka);
    }

    private Object createRow(UUID id) throws Exception {
        Class<?> rowClass = Class.forName("com.travexa.outbox.OutboxRelay$Row");

        Constructor<?> constructor = rowClass.getDeclaredConstructor(
                UUID.class, String.class, String.class, String.class);

        constructor.setAccessible(true);

        return constructor.newInstance(
                id, "trip-events", "trip-1", "{\"type\":\"TRIP_CREATED\"}");
    }

    @Test
    void relayPublishesEventAndMarksItAsPublished() throws Exception {
        UUID eventId = UUID.randomUUID();

        when(query.list()).thenReturn(List.of(createRow(eventId)));

        when(kafka.send("trip-events", "trip-1", "{\"type\":\"TRIP_CREATED\"}"))
                .thenReturn(CompletableFuture.completedFuture(null));

        relay.relay();

        verify(kafka).send("trip-events", "trip-1", "{\"type\":\"TRIP_CREATED\"}");
        verify(jdbc, times(2)).sql(anyString());
        verify(statement).update();
    }

    @Test
    void relayDoesNotMarkEventPublishedWhenKafkaFails() throws Exception {
        UUID eventId = UUID.randomUUID();

        when(query.list()).thenReturn(List.of(createRow(eventId)));

        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(
                        new RuntimeException("Kafka unavailable")));

        relay.relay();

        verify(kafka).send(anyString(), anyString(), anyString());
        verify(jdbc, times(1)).sql(anyString());
        verify(statement, never()).update();
    }
}