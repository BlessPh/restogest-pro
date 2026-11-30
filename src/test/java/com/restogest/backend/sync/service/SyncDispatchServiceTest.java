package com.restogest.backend.sync.service;

import static com.restogest.backend.sync.dto.SyncDtos.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.sync.client.SyncClient;
import com.restogest.backend.sync.config.SyncProperties;
import com.restogest.backend.sync.repository.SyncRepository;
import com.restogest.backend.sync.repository.SyncRepository.ClaimedBatch;
import com.restogest.backend.sync.repository.SyncRepository.OutboxEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncDispatchServiceTest {
    private SyncRepository repository;
    private SyncClient client;
    private SyncDispatchService service;
    private OutboxEvent event;

    @BeforeEach
    void setUp() {
        repository = mock(SyncRepository.class);
        client = mock(SyncClient.class);
        service = new SyncDispatchService(repository, client, properties());
        event = new OutboxEvent("event-1", "ORDER", "42", "ORDER_SUBMITTED",
            "{\"orderId\":42}", 1, 2, Instant.parse("2026-11-30T10:00:00Z"));
        when(repository.claimBatch(eq(50), eq(5), any(), eq(Duration.ofMinutes(2))))
            .thenReturn(new ClaimedBatch("lock-1", List.of(event)));
    }

    @Test
    void acknowledgesAcceptedEvent() {
        when(client.send(any())).thenReturn(new SyncBatchResponse(
            List.of(new SyncEventResult("event-1", "ACKED", null)), Instant.now()));

        SyncDispatchService.DispatchResult result = service.dispatchOnce();

        assertThat(result.acknowledged()).isEqualTo(1);
        verify(repository).acknowledge(eq("event-1"), eq("lock-1"), any());
        verify(repository, never()).fail(anyString(), anyString(), anyString(), any(), anyBoolean());
    }

    @Test
    void retriesWhenCloudIsUnavailable() {
        when(client.send(any())).thenThrow(new IllegalStateException("offline"));

        SyncDispatchService.DispatchResult result = service.dispatchOnce();

        assertThat(result.failed()).isEqualTo(1);
        verify(repository).fail(eq("event-1"), eq("lock-1"), contains("offline"), any(), eq(false));
    }

    @Test
    void permanentlyRejectsConflictingEventId() {
        when(client.send(any())).thenReturn(new SyncBatchResponse(
            List.of(new SyncEventResult("event-1", "REJECTED", "EVENT_ID_CONFLICT")), Instant.now()));

        service.dispatchOnce();

        verify(repository).fail(eq("event-1"), eq("lock-1"), eq("EVENT_ID_CONFLICT"), any(), eq(true));
    }

    @Test
    void capsExponentialBackoff() {
        assertThat(service.backoff(1)).isEqualTo(Duration.ofSeconds(10));
        assertThat(service.backoff(4)).isEqualTo(Duration.ofSeconds(80));
        assertThat(service.backoff(12)).isEqualTo(Duration.ofMinutes(5));
    }

    private SyncProperties properties() {
        return new SyncProperties(true, "local-1", "https://cloud.example", "x".repeat(32),
            50, 5000, Duration.ofMinutes(2), Duration.ofSeconds(10), Duration.ofMinutes(5),
            5, Duration.ofSeconds(5), Duration.ofSeconds(20), false);
    }
}
