package com.restogest.backend.inventory.service;

import static com.restogest.backend.inventory.dto.InventoryDtos.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.common.util.RequestHasher;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.inventory.repository.InventoryRepository.ExistingOperation;
import com.restogest.backend.inventory.repository.InventoryRepository.IdempotencyClaim;
import com.restogest.backend.inventory.repository.InventoryRepository.ExitHeader;
import com.restogest.backend.inventory.repository.InventoryRepository.ExitLine;
import com.restogest.backend.inventory.repository.InventoryRepository.ProductUnit;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {
    private InventoryRepository repository;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        repository = mock(InventoryRepository.class);
        service = new InventoryService(repository, new RequestHasher());
        when(repository.userHasRole("magasinier", "ADMIN")).thenReturn(true);
        when(repository.warehouseExists(1L)).thenReturn(true);
        when(repository.userId("magasinier")).thenReturn(7L);
        when(repository.insertExit(anyString(),eq(1L),eq(7L),any(),anyString(),anyString(),anyString(),any()))
            .thenReturn(20L);
        when(repository.claimIdempotency(anyString(),eq("CREATE_STOCK_EXIT"),anyString()))
            .thenAnswer(invocation -> new IdempotencyClaim(invocation.getArgument(2),null));
        when(repository.exit(20L)).thenReturn(mock(StockExitResponse.class));
    }

    @Test
    void acceptsHalfCaseProducingWholeBottles() {
        when(repository.productUnit(10L,2L)).thenReturn(drink("24"));

        service.createExit(exit("0.5"), "idem-1", "magasinier");

        verify(repository).insertExitLine(eq(20L),eq(10L),eq(new BigDecimal("0.5")),eq(2L),
            eq(new BigDecimal("24")),eq(new BigDecimal("12.0")));
    }

    @Test
    void rejectsDrinkQuantityOtherThanOneOrHalfCase() {
        when(repository.productUnit(10L,2L)).thenReturn(drink("24"));

        assertThatThrownBy(() -> service.createExit(exit("2"), "idem-2", "magasinier"))
            .isInstanceOfSatisfying(ApiException.class, error ->
                org.assertj.core.api.Assertions.assertThat(error.code()).isEqualTo("INVALID_DRINK_EXIT"));
    }

    @Test
    void rejectsHalfCaseProducingFractionalBottle() {
        when(repository.productUnit(10L,2L)).thenReturn(drink("25"));

        assertThatThrownBy(() -> service.createExit(exit("0.5"), "idem-3", "magasinier"))
            .isInstanceOfSatisfying(ApiException.class, error ->
                org.assertj.core.api.Assertions.assertThat(error.code()).isEqualTo("INVALID_HALF_CASE"));
    }

    @Test
    void rejectsValidationWhenStockIsInsufficient() {
        when(repository.lockExit(30L)).thenReturn(new ExitHeader(30L,1L,"PENDING"));
        when(repository.exitLines(30L)).thenReturn(List.of(new ExitLine(31L,10L,new BigDecimal("24"))));
        when(repository.onHand(1L,10L)).thenReturn(new BigDecimal("12"));

        when(repository.claimIdempotency(eq("validate-1"),eq("VALIDATE_STOCK_EXIT:30"),anyString()))
            .thenAnswer(invocation -> new IdempotencyClaim(invocation.getArgument(2),null));
        assertThatThrownBy(() -> service.validateExit(30L,new ValidateExitRequest(null),"validate-1","magasinier"))
            .isInstanceOfSatisfying(ApiException.class, error ->
                org.assertj.core.api.Assertions.assertThat(error.code()).isEqualTo("INSUFFICIENT_STOCK"));
        verify(repository,never()).addBalance(anyLong(),anyLong(),any());
    }

    @Test
    void rejectsReusedIdempotencyKeyWithDifferentPayload() {
        when(repository.claimIdempotency(eq("idem-4"),eq("CREATE_STOCK_EXIT"),anyString()))
            .thenReturn(new IdempotencyClaim("different-hash",20L));

        assertThatThrownBy(() -> service.createExit(exit("1"),"idem-4","magasinier"))
            .isInstanceOfSatisfying(ApiException.class, error ->
                org.assertj.core.api.Assertions.assertThat(error.code()).isEqualTo("IDEMPOTENCY_CONFLICT"));
    }

    private StockExitRequest exit(String quantity) {
        return new StockExitRequest("1","BAR_RESTOCK",null,
            List.of(new StockExitLineRequest("10",new BigDecimal(quantity),"2")));
    }

    private ProductUnit drink(String factor) {
        return new ProductUnit(10L,"Coca-Cola","DRINK",1L,2L,"CASE",new BigDecimal(factor));
    }
}
