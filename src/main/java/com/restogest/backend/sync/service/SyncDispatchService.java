package com.restogest.backend.sync.service;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.sync.client.SyncClient;
import com.restogest.backend.sync.config.SyncProperties;
import com.restogest.backend.sync.repository.SyncRepository;
import com.restogest.backend.sync.repository.SyncRepository.ClaimedBatch;
import com.restogest.backend.sync.repository.SyncRepository.OutboxEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "restogest.sync", name = "enabled", havingValue = "true")
public class SyncDispatchService {
    private final SyncRepository repository;
    private final SyncClient client;
    private final SyncProperties properties;

    public SyncDispatchService(SyncRepository repository, SyncClient client, SyncProperties properties) {
        this.repository = repository;
        this.client = client;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${restogest.sync.poll-interval-ms:5000}")
    public void scheduledDispatch() {
        dispatchOnce();
    }

    public DispatchResult dispatchOnce() {
        Instant now = Instant.now();
        ClaimedBatch claimed = repository.claimBatch(
            properties.batchSize(), properties.maxAttempts(), now, properties.lockDuration());
        if (claimed.events().isEmpty()) return new DispatchResult(0, 0, 0);
        try {
            SyncBatchRequest request = new SyncBatchRequest(properties.sourceInstanceId(),
                claimed.events().stream().map(OutboxEvent::toRequest).toList());
            SyncBatchResponse response = client.send(request);
            return applyResponse(claimed, response, Instant.now());
        } catch (RuntimeException exception) {
            for (OutboxEvent event : claimed.events()) {
                fail(claimed.lockToken(), event, exception.getClass().getSimpleName() + ": " + exception.getMessage(), now);
            }
            return new DispatchResult(claimed.events().size(), 0, claimed.events().size());
        }
    }

    private DispatchResult applyResponse(ClaimedBatch claimed, SyncBatchResponse response, Instant now) {
        Map<String, SyncEventResult> results = new HashMap<>();
        if (response != null && response.results() != null) {
            for (SyncEventResult result : response.results()) results.putIfAbsent(result.eventId(), result);
        }
        int acknowledged = 0;
        int failed = 0;
        for (OutboxEvent event : claimed.events()) {
            SyncEventResult result = results.get(event.eventId());
            if (result != null && List.of("ACKED", "DUPLICATE").contains(result.status())) {
                repository.acknowledge(event.eventId(), claimed.lockToken(), now);
                acknowledged++;
            } else if (result != null && "REJECTED".equals(result.status())) {
                repository.fail(event.eventId(), claimed.lockToken(),
                    result.errorCode() == null ? "Événement rejeté par le cloud" : result.errorCode(), now, true);
                failed++;
            } else {
                String reason = result == null ? "Accusé de réception absent" : "Statut cloud inconnu: " + result.status();
                fail(claimed.lockToken(), event, reason, now);
                failed++;
            }
        }
        return new DispatchResult(claimed.events().size(), acknowledged, failed);
    }

    private void fail(String lockToken, OutboxEvent event, String reason, Instant now) {
        boolean dead = event.attemptCount() >= properties.maxAttempts();
        repository.fail(event.eventId(), lockToken, reason, now.plus(backoff(event.attemptCount())), dead);
    }

    Duration backoff(int attempt) {
        Duration delay = properties.initialBackoff();
        for (int i = 1; i < attempt && delay.compareTo(properties.maxBackoff()) < 0; i++) {
            delay = delay.multipliedBy(2);
            if (delay.compareTo(properties.maxBackoff()) > 0) return properties.maxBackoff();
        }
        return delay.compareTo(properties.maxBackoff()) > 0 ? properties.maxBackoff() : delay;
    }

    public record DispatchResult(int claimed, int acknowledged, int failed) {}
}
