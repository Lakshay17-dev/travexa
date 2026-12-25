package com.travexa.outbox;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxRelay {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxRelay.class);

    private record Row(UUID id, String topic, String key, String payload) {}

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(
            JdbcClient jdbc,
            KafkaTemplate<String, String> kafka
    ) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${travexa.outbox.poll-ms:1000}")
    @Transactional
    public void relay() {

        List<Row> rows = jdbc.sql("""
                SELECT id, topic, message_key, payload
                FROM outbox_events
                WHERE published_at IS NULL
                ORDER BY created_at
                LIMIT 50
                FOR UPDATE SKIP LOCKED
                """)
                .query((rs, rowNum) -> new Row(
                        rs.getObject("id", UUID.class),
                        rs.getString("topic"),
                        rs.getString("message_key"),
                        rs.getString("payload")
                ))
                .list();

        for (Row row : rows) {
            try {
                kafka.send(row.topic(), row.key(), row.payload())
                        .get(5, TimeUnit.SECONDS);

            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;

            } catch (Exception exception) {
                log.warn(
                        "Kafka unavailable. Event {} will be retried: {}",
                        row.id(),
                        exception.toString()
                );
                return;
            }

            jdbc.sql("""
                    UPDATE outbox_events
                    SET published_at = now()
                    WHERE id = :id
                    """)
                    .param("id", row.id())
                    .update();
        }
    }

    @Scheduled(cron = "0 15 * * * *")
    @Transactional
    public void purge() {

        int deleted = jdbc.sql("""
                DELETE FROM outbox_events
                WHERE published_at < now() - interval '1 day'
                """)
                .update();

        if (deleted > 0) {
            log.info("Purged {} published outbox events", deleted);
        }
    }
}