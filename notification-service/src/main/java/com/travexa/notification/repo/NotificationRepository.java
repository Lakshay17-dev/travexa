package com.travexa.notification.repo;

import com.travexa.notification.domain.Notification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    boolean existsByEventIdAndRecipientEmailIgnoreCase(
            UUID eventId,
            String email);

    Page<Notification> findByRecipientUserId(
            UUID userId,
            Pageable pageable);

    long countByRecipientUserIdAndReadFalse(UUID userId);

    Optional<Notification> findByIdAndRecipientUserId(
            UUID id,
            UUID userId);

    @Query("""
            select n
            from Notification n
            where n.status in :statuses
              and n.nextAttemptAt <= :now
            order by n.nextAttemptAt
            """)
    List<Notification> findDue(
            @Param("statuses") List<Notification.Status> statuses,
            @Param("now") Instant now,
            Pageable pageable);
}