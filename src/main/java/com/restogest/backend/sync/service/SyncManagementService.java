package com.restogest.backend.sync.service;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.sync.config.SyncProperties;
import com.restogest.backend.sync.repository.SyncRepository;
import java.time.Instant;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SyncManagementService {
    private final SyncRepository repository;
    private final SyncProperties properties;
    private final ObjectProvider<SyncDispatchService> dispatch;

    public SyncManagementService(SyncRepository repository, SyncProperties properties,
                                 ObjectProvider<SyncDispatchService> dispatch) {
        this.repository = repository;
        this.properties = properties;
        this.dispatch = dispatch;
    }

    @Transactional(readOnly = true)
    public SyncStatusResponse status() {
        return new SyncStatusResponse(properties.enabled(), properties.sourceInstanceId(),
            repository.statusCounts(), repository.oldestPendingAt());
    }

    @Transactional(readOnly = true)
    public Page<SyncErrorResponse> errors(Pageable pageable) {
        Pageable safe = PageRequest.of(Math.max(0, pageable.getPageNumber()),
            Math.min(100, Math.max(1, pageable.getPageSize())));
        return repository.errors(safe);
    }

    @Transactional
    public void retry(String eventId) {
        if (!repository.retry(eventId, Instant.now())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SYNC_EVENT_NOT_RETRYABLE",
                "Événement de synchronisation introuvable ou non relançable");
        }
    }

    public SyncDispatchService.DispatchResult dispatchOnce() {
        SyncDispatchService service = dispatch.getIfAvailable();
        if (service == null) {
            throw new ApiException(HttpStatus.CONFLICT, "SYNC_DISABLED", "La synchronisation sortante est désactivée");
        }
        return service.dispatchOnce();
    }
}
