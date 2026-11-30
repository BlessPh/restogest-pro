package com.restogest.backend.sync.api;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.sync.service.SyncInboxService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sync")
@Profile("cloud-replica")
public class SyncInboxController {
    private final SyncInboxService service;

    public SyncInboxController(SyncInboxService service) {
        this.service = service;
    }

    @PostMapping("/events")
    @PreAuthorize("hasRole('SYNC_CLIENT')")
    @Operation(security = @SecurityRequirement(name = "syncToken"),
        summary = "Réception idempotente d'un lot d'événements répliqués")
    public SyncBatchResponse receive(@Valid @RequestBody SyncBatchRequest request) {
        return service.receive(request);
    }
}
