package com.restogest.backend.preparation.service;

import static com.restogest.backend.preparation.dto.PreparationDtos.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.inventory.freezer.repository.FreezerRepository;
import com.restogest.backend.inventory.freezer.service.FreezerService;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.preparation.repository.PreparationRepository;
import com.restogest.backend.preparation.repository.PreparationRepository.ItemState;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class PreparationServiceTest {
    @Test
    void servingBarItemConsumesReservedBottlesAndAuditsTransition() {
        PreparationRepository repository = mock(PreparationRepository.class);
        InventoryRepository users = mock(InventoryRepository.class);
        FreezerRepository access = mock(FreezerRepository.class);
        FreezerService freezer = mock(FreezerService.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        PreparationService service = new PreparationService(repository, users, access, freezer, events);
        ItemState state = new ItemState(5, 6, 7, "READY", "BAR", 8, 9);
        PreparationItemResponse item = new PreparationItemResponse(
            "5", "7", "Cola", "1", null, null, List.of(), "SERVED", null, Instant.now(), Instant.now());
        PreparationTicketResponse ticket = new PreparationTicketResponse(
            "6", "BAR-6", "4", "BAR", "SERVED", "10", "T1", "9", Instant.now(), Instant.now(), List.of(item));
        when(repository.lockItem(5)).thenReturn(state);
        when(repository.ticket(6)).thenReturn(ticket);
        when(users.userHasRole("server", "ADMIN")).thenReturn(true);
        when(users.userId("server")).thenReturn(11L);

        service.served(5, "server");

        verify(freezer).consume(7, "server");
        verify(repository).transition(eq(state), eq("SERVED"), eq("SERVED"), isNull(), eq(11L), any());
        verify(events).publishEvent(any(PreparationChangedEvent.class));
    }

}
