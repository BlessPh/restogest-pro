package com.restogest.backend.sync.service;

import static com.restogest.backend.sync.dto.SyncDtos.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.sync.repository.SyncRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncInboxServiceTest {
    private SyncRepository repository;
    private SyncInboxService service;
    private SyncEvent event;

    @BeforeEach
    void setUp() {
        repository = mock(SyncRepository.class);
        service = new SyncInboxService(repository);
        event = new SyncEvent("event-1", "ORDER", "42", "ORDER_SUBMITTED",
            "{\"orderId\":42}", 1, Instant.parse("2026-11-30T10:00:00Z"));
    }

    @Test
    void storesAndAcknowledgesNewEvent() {
        when(repository.insertInbox(eq("local-1"), eq(event), anyString(), any())).thenReturn(true);

        SyncBatchResponse response = service.receive(new SyncBatchRequest("local-1", List.of(event)));

        assertThat(response.results()).extracting(SyncEventResult::status).containsExactly("ACKED");
    }

    @Test
    void acknowledgesExactDuplicateWithoutWritingAgain() {
        when(repository.inboxHash("event-1")).thenAnswer(invocation -> hashFromFirstReceive());
        String expectedHash = captureHashFromFreshReceive();
        reset(repository);
        when(repository.inboxHash("event-1")).thenReturn(expectedHash);

        SyncBatchResponse response = service.receive(new SyncBatchRequest("local-1", List.of(event)));

        assertThat(response.results()).extracting(SyncEventResult::status).containsExactly("DUPLICATE");
        verify(repository, never()).insertInbox(anyString(), any(), anyString(), any());
    }

    @Test
    void rejectsReusedEventIdWithDifferentPayload() {
        when(repository.inboxHash("event-1")).thenReturn("different-hash");

        SyncBatchResponse response = service.receive(new SyncBatchRequest("local-1", List.of(event)));

        assertThat(response.results().getFirst().status()).isEqualTo("REJECTED");
        assertThat(response.results().getFirst().errorCode()).isEqualTo("EVENT_ID_CONFLICT");
    }

    private String captureHashFromFreshReceive() {
        when(repository.insertInbox(eq("local-1"), eq(event), anyString(), any())).thenAnswer(invocation -> {
            throw new HashCaptured(invocation.getArgument(2));
        });
        try {
            service.receive(new SyncBatchRequest("local-1", List.of(event)));
            throw new AssertionError("Hash non capturé");
        } catch (HashCaptured captured) {
            return captured.hash;
        }
    }

    private String hashFromFirstReceive() {
        return null;
    }

    private static class HashCaptured extends RuntimeException {
        private final String hash;
        HashCaptured(String hash) { this.hash = hash; }
    }
}
