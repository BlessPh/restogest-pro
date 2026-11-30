package com.restogest.backend.sync.repository;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class SyncRepository {
    private final JdbcTemplate jdbc;

    public SyncRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public ClaimedBatch claimBatch(int batchSize, int maxAttempts, Instant now, Duration lockDuration) {
        String lockToken = UUID.randomUUID().toString();
        List<OutboxEvent> events = jdbc.query("""
            SELECT event_id,aggregate_type,aggregate_id,event_type,payload,schema_version,
                   attempt_count,created_at
            FROM sync_outbox current_event
            WHERE current_event.attempt_count<? AND (
                (current_event.status IN ('PENDING','FAILED') AND current_event.next_attempt_at<=?)
                OR (current_event.status='SENT' AND current_event.lock_until IS NOT NULL AND current_event.lock_until<=?)
            ) AND NOT EXISTS (
                SELECT 1 FROM sync_outbox previous_event
                WHERE previous_event.aggregate_type=current_event.aggregate_type
                  AND previous_event.aggregate_id=current_event.aggregate_id
                  AND previous_event.status<>'ACKED'
                  AND (previous_event.created_at<current_event.created_at
                    OR (previous_event.created_at=current_event.created_at AND previous_event.event_id<current_event.event_id))
            )
            ORDER BY current_event.created_at,current_event.event_id
            LIMIT ? FOR UPDATE SKIP LOCKED
            """, (rs, row) -> new OutboxEvent(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getInt(6), rs.getInt(7) + 1, instant(rs.getObject(8))),
            maxAttempts, Timestamp.from(now), Timestamp.from(now), batchSize);
        if (events.isEmpty()) return new ClaimedBatch(lockToken, List.of());
        Instant lockUntil = now.plus(lockDuration);
        for (OutboxEvent event : events) {
            jdbc.update("""
                UPDATE sync_outbox
                SET status='SENT',attempt_count=attempt_count+1,sent_at=?,lock_token=?,lock_until=?,last_error=NULL
                WHERE event_id=?
                """, Timestamp.from(now), lockToken, Timestamp.from(lockUntil), event.eventId());
        }
        return new ClaimedBatch(lockToken, events);
    }

    public void acknowledge(String eventId, String lockToken, Instant now) {
        jdbc.update("""
            UPDATE sync_outbox
            SET status='ACKED',acked_at=?,lock_token=NULL,lock_until=NULL,last_error=NULL
            WHERE event_id=? AND status='SENT' AND lock_token=?
            """, Timestamp.from(now), eventId, lockToken);
    }

    public void fail(String eventId, String lockToken, String error, Instant nextAttemptAt, boolean dead) {
        jdbc.update("""
            UPDATE sync_outbox
            SET status=?,next_attempt_at=?,last_error=?,lock_token=NULL,lock_until=NULL
            WHERE event_id=? AND status='SENT' AND lock_token=?
            """, dead ? "DEAD" : "FAILED", Timestamp.from(nextAttemptAt), abbreviate(error), eventId, lockToken);
    }

    public Map<String, Long> statusCounts() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String status : List.of("PENDING", "SENT", "FAILED", "DEAD", "ACKED")) result.put(status, 0L);
        jdbc.query("SELECT status,COUNT(*) FROM sync_outbox GROUP BY status",
            (org.springframework.jdbc.core.RowCallbackHandler) rs ->
                result.put(rs.getString(1), rs.getLong(2)));
        return result;
    }

    public Instant oldestPendingAt() {
        Object value = jdbc.queryForObject("""
            SELECT MIN(created_at) FROM sync_outbox WHERE status IN ('PENDING','SENT','FAILED')
            """, Object.class);
        return instant(value);
    }

    public Page<SyncErrorResponse> errors(Pageable pageable) {
        long total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM sync_outbox WHERE status IN ('FAILED','DEAD')", Long.class);
        List<SyncErrorResponse> rows = jdbc.query("""
            SELECT event_id,aggregate_type,aggregate_id,event_type,status,attempt_count,
                   next_attempt_at,last_error,created_at
            FROM sync_outbox WHERE status IN ('FAILED','DEAD')
            ORDER BY created_at,event_id LIMIT ? OFFSET ?
            """, (rs, row) -> new SyncErrorResponse(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getInt(6), instant(rs.getObject(7)), rs.getString(8),
                instant(rs.getObject(9))), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(rows, pageable, total);
    }

    public boolean retry(String eventId, Instant now) {
        return jdbc.update("""
            UPDATE sync_outbox
            SET status='PENDING',attempt_count=0,next_attempt_at=?,last_error=NULL,
                lock_token=NULL,lock_until=NULL
            WHERE event_id=? AND status IN ('FAILED','DEAD')
            """, Timestamp.from(now), eventId) == 1;
    }

    public String inboxHash(String eventId) {
        try {
            return jdbc.queryForObject("SELECT payload_hash FROM sync_inbox WHERE event_id=?", String.class, eventId);
        } catch (EmptyResultDataAccessException exception) {
            return null;
        }
    }

    public boolean insertInbox(String sourceInstanceId, SyncEvent event, String hash, Instant receivedAt) {
        return jdbc.update("""
            INSERT IGNORE INTO sync_inbox(event_id,source_instance_id,aggregate_type,aggregate_id,event_type,
                payload,payload_hash,schema_version,occurred_at,received_at)
            VALUES(?,?,?,?,?,CAST(? AS JSON),?,?,?,?)
            """, event.eventId(), sourceInstanceId, event.aggregateType(), event.aggregateId(), event.eventType(),
            event.payload(), hash, event.schemaVersion(), Timestamp.from(event.occurredAt()),
            Timestamp.from(receivedAt)) == 1;
    }

    private static String abbreviate(String value) {
        if (value == null || value.isBlank()) return "Erreur de synchronisation sans détail";
        String clean = value.replaceAll("[\\r\\n]+", " ").trim();
        return clean.length() <= 2000 ? clean : clean.substring(0, 2000);
    }

    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof LocalDateTime dateTime) return dateTime.toInstant(ZoneOffset.UTC);
        throw new IllegalArgumentException("Date SQL inattendue");
    }

    public record OutboxEvent(String eventId, String aggregateType, String aggregateId,
                              String eventType, String payload, int schemaVersion,
                              int attemptCount, Instant occurredAt) {
        public SyncEvent toRequest() {
            return new SyncEvent(eventId, aggregateType, aggregateId, eventType, payload, schemaVersion, occurredAt);
        }
    }

    public record ClaimedBatch(String lockToken, List<OutboxEvent> events) {}
}
