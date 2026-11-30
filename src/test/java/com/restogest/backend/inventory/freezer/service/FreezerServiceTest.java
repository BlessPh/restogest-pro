package com.restogest.backend.inventory.freezer.service;

import static com.restogest.backend.inventory.freezer.dto.FreezerDtos.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.common.util.RequestHasher;
import com.restogest.backend.inventory.freezer.repository.FreezerRepository;
import com.restogest.backend.inventory.freezer.repository.FreezerRepository.*;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.inventory.repository.InventoryRepository.IdempotencyClaim;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FreezerServiceTest {
    private FreezerRepository freezers;
    private InventoryRepository inventory;
    private FreezerService service;

    @BeforeEach
    void setUp(){
        freezers=mock(FreezerRepository.class);inventory=mock(InventoryRepository.class);
        service=new FreezerService(freezers,inventory,new RequestHasher());
        when(inventory.userHasRole(anyString(),eq("ADMIN"))).thenReturn(true);
        when(inventory.userId(anyString())).thenReturn(7L);
        when(freezers.salesPointExists(1L)).thenReturn(true);
    }

    @Test
    void replenishesWithCalculatedBottleQuantity(){
        when(freezers.freezer(2L)).thenReturn(freezer());
        when(inventory.claimIdempotency(eq("key-1"),eq("CONFIRM_FREEZER_REPLENISHMENT"),anyString()))
            .thenAnswer(i->new IdempotencyClaim(i.getArgument(2),null));
        when(freezers.exitByCode("SOR-1")).thenReturn(new ExitForReplenishment(10L,"SOR-1","VALIDATED"));
        when(freezers.replenishableLines(10L)).thenReturn(List.of(
            new ReplenishableLine(11L,20L,"Coca-Cola",new BigDecimal("12"),"DRINK","BOTTLE")));
        when(freezers.insertReplenishment(anyString(),eq(10L),eq(2L),eq(7L),any(),eq("key-1"),anyString())).thenReturn(30L);
        when(freezers.insertReplenishmentLine(30L,11L,20L,new BigDecimal("12"))).thenReturn(31L);
        when(freezers.replenishment(30L)).thenReturn(mock(ReplenishmentResponse.class));

        service.replenish(new ReplenishmentRequest("SOR-1","2"),"key-1","barman");

        verify(freezers).updateBalance(2L,20L,new BigDecimal("12"),BigDecimal.ZERO);
        verify(freezers).movement(eq(2L),eq(20L),eq(new BigDecimal("12")),eq(BigDecimal.ZERO),
            eq("REPLENISHMENT"),eq("FREEZER_REPLENISHMENT_LINE"),eq(31L),eq(7L),any());
    }

    @Test
    void rejectsReplenishmentContainingIngredient(){
        when(freezers.freezer(2L)).thenReturn(freezer());
        when(inventory.claimIdempotency(anyString(),anyString(),anyString()))
            .thenAnswer(i->new IdempotencyClaim(i.getArgument(2),null));
        when(freezers.exitByCode("SOR-2")).thenReturn(new ExitForReplenishment(10L,"SOR-2","VALIDATED"));
        when(freezers.replenishableLines(10L)).thenReturn(List.of(
            new ReplenishableLine(11L,20L,"Riz",new BigDecimal("25"),"INGREDIENT","KG")));

        assertThatThrownBy(()->service.replenish(new ReplenishmentRequest("SOR-2","2"),"key-2","barman"))
            .isInstanceOfSatisfying(ApiException.class,e->assertThat(e.code()).isEqualTo("INVALID_REPLENISHMENT"));
        verify(freezers,never()).insertReplenishment(anyString(),anyLong(),anyLong(),anyLong(),any(),anyString(),anyString());
    }

    @Test
    void reservesAcrossFreezersInRepositoryPriorityOrder(){
        when(freezers.lockReservations(100L)).thenReturn(List.of(),List.of(
            row(1L,2L,"F-A","3","RESERVED"),row(2L,3L,"F-B","3","RESERVED")));
        when(freezers.lockAvailable(1L,20L)).thenReturn(List.of(
            new AvailableFreezer(2L,"F-A",new BigDecimal("3")),new AvailableFreezer(3L,"F-B",new BigDecimal("5"))));
        when(freezers.insertReservation(eq(100L),eq(1L),eq(2L),eq(20L),eq(new BigDecimal("3")),eq(7L),any())).thenReturn(1L);
        when(freezers.insertReservation(eq(100L),eq(1L),eq(3L),eq(20L),eq(new BigDecimal("3")),eq(7L),any())).thenReturn(2L);

        DrinkReservationResult result=service.reserve(100L,1L,20L,new BigDecimal("6"),"serveur");

        assertThat(result.totalQuantity()).isEqualByComparingTo("6");
        assertThat(result.allocations()).hasSize(2);
        verify(freezers).updateBalance(2L,20L,BigDecimal.ZERO,new BigDecimal("3"));
        verify(freezers).updateBalance(3L,20L,BigDecimal.ZERO,new BigDecimal("3"));
    }

    @Test
    void rejectsReservationWhenAggregateAvailableIsInsufficient(){
        when(freezers.lockReservations(100L)).thenReturn(List.of());
        when(freezers.lockAvailable(1L,20L)).thenReturn(List.of(new AvailableFreezer(2L,"F-A",new BigDecimal("2"))));

        assertThatThrownBy(()->service.reserve(100L,1L,20L,new BigDecimal("3"),"serveur"))
            .isInstanceOfSatisfying(ApiException.class,e->assertThat(e.code()).isEqualTo("INSUFFICIENT_FREEZER_STOCK"));
        verify(freezers,never()).insertReservation(anyLong(),anyLong(),anyLong(),anyLong(),any(),anyLong(),any());
    }

    @Test
    void releaseOnlyDecreasesReservedStock(){
        ReservationRow reserved=row(1L,2L,"F-A","2","RESERVED");
        ReservationRow released=row(1L,2L,"F-A","2","RELEASED");
        when(freezers.lockReservations(100L)).thenReturn(List.of(reserved),List.of(released));

        DrinkReservationResult result=service.release(100L,"serveur");

        assertThat(result.status()).isEqualTo("RELEASED");
        verify(freezers).updateBalance(2L,20L,BigDecimal.ZERO,new BigDecimal("-2"));
    }

    @Test
    void consumeDecreasesPhysicalAndReservedStockOnce(){
        ReservationRow reserved=row(1L,2L,"F-A","2","RESERVED");
        ReservationRow consumed=row(1L,2L,"F-A","2","CONSUMED");
        when(freezers.lockReservations(100L)).thenReturn(List.of(reserved),List.of(consumed));

        DrinkReservationResult result=service.consume(100L,"barman");

        assertThat(result.status()).isEqualTo("CONSUMED");
        verify(freezers).updateBalance(2L,20L,new BigDecimal("-2"),new BigDecimal("-2"));
    }

    @Test
    void repeatedConsumeIsIdempotent(){
        ReservationRow consumed=row(1L,2L,"F-A","2","CONSUMED");
        when(freezers.lockReservations(100L)).thenReturn(List.of(consumed));

        service.consume(100L,"barman");

        verify(freezers,never()).updateBalance(anyLong(),anyLong(),any(),any());
        verify(freezers,never()).movement(anyLong(),anyLong(),any(),any(),anyString(),anyString(),anyLong(),anyLong(),any());
    }

    private FreezerResponse freezer(){return new FreezerResponse("2","1","Bar principal","F-A","Congélateur A",10,true);}
    private ReservationRow row(long id,long freezerId,String code,String quantity,String status){
        return new ReservationRow(id,100L,1L,freezerId,code,20L,new BigDecimal(quantity),status);
    }
}
