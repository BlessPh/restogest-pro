package com.restogest.backend.sync.service;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.sync.repository.SyncRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SyncInboxService {
    private final SyncRepository repository;

    public SyncInboxService(SyncRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public SyncBatchResponse receive(SyncBatchRequest request) {
        Instant receivedAt = Instant.now();
        List<SyncEventResult> results = new ArrayList<>();
        for (SyncEvent event : request.events()) {
            String hash = hash(event);
            String existing = repository.inboxHash(event.eventId());
            if (existing != null) {
                results.add(new SyncEventResult(event.eventId(),
                    existing.equals(hash) ? "DUPLICATE" : "REJECTED",
                    existing.equals(hash) ? null : "EVENT_ID_CONFLICT"));
                continue;
            }
            boolean inserted = repository.insertInbox(request.sourceInstanceId(), event, hash, receivedAt);
            if (inserted) {
                results.add(new SyncEventResult(event.eventId(), "ACKED", null));
            } else {
                String concurrentHash = repository.inboxHash(event.eventId());
                results.add(new SyncEventResult(event.eventId(),
                    hash.equals(concurrentHash) ? "DUPLICATE" : "REJECTED",
                    hash.equals(concurrentHash) ? null : "EVENT_ID_CONFLICT"));
            }
        }
        return new SyncBatchResponse(List.copyOf(results), receivedAt);
    }

    private String hash(SyncEvent event) {
        String canonical = String.join("\n", event.aggregateType(), event.aggregateId(), event.eventType(),
            Integer.toString(event.schemaVersion()), event.occurredAt().toString(), event.payload());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponible", exception);
        }
    }
}
