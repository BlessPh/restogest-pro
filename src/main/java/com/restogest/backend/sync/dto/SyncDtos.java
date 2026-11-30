package com.restogest.backend.sync.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class SyncDtos {
    private SyncDtos() {}

    public record SyncEvent(
        @NotBlank @Size(max = 36) String eventId,
        @NotBlank @Size(max = 60) String aggregateType,
        @NotBlank @Size(max = 80) String aggregateId,
        @NotBlank @Size(max = 80) String eventType,
        @NotBlank String payload,
        @Positive int schemaVersion,
        @NotNull Instant occurredAt
    ) {}

    public record SyncBatchRequest(
        @NotBlank @Size(max = 100) String sourceInstanceId,
        @NotEmpty @Size(max = 500) List<@Valid SyncEvent> events
    ) {}

    public record SyncEventResult(String eventId, String status, String errorCode) {}

    public record SyncBatchResponse(List<SyncEventResult> results, Instant receivedAt) {}

    public record SyncStatusResponse(
        boolean enabled,
        String sourceInstanceId,
        Map<String, Long> counts,
        Instant oldestPendingAt
    ) {}

    public record SyncErrorResponse(
        String eventId,
        String aggregateType,
        String aggregateId,
        String eventType,
        String status,
        int attemptCount,
        Instant nextAttemptAt,
        String lastError,
        Instant createdAt
    ) {}
}
