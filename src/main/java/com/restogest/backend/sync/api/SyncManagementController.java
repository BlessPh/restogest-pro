package com.restogest.backend.sync.api;

import static com.restogest.backend.sync.dto.SyncDtos.*;

import com.restogest.backend.sync.service.SyncDispatchService.DispatchResult;
import com.restogest.backend.sync.service.SyncManagementService;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sync")
@Profile("!cloud-replica")
@PreAuthorize("hasRole('ADMIN')")
public class SyncManagementController {
    private final SyncManagementService service;

    public SyncManagementController(SyncManagementService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public SyncStatusResponse status() {
        return service.status();
    }

    @GetMapping("/errors")
    public Page<SyncErrorResponse> errors(Pageable pageable) {
        return service.errors(pageable);
    }

    @PostMapping("/errors/{eventId}/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retry(@PathVariable String eventId) {
        service.retry(eventId);
    }

    @PostMapping("/dispatch")
    public DispatchResult dispatch() {
        return service.dispatchOnce();
    }
}
