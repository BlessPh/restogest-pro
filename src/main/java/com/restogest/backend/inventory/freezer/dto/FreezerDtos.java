package com.restogest.backend.inventory.freezer.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class FreezerDtos {
    private FreezerDtos() {}

    public record FreezerRequest(@NotBlank String salesPointId,
                                 @NotBlank @Size(max=40) String code,
                                 @NotBlank @Size(max=120) String name,
                                 @NotNull @Min(0) Integer allocationPriority,
                                 Boolean active) {}
    public record FreezerResponse(String id,String salesPointId,String salesPointName,String code,String name,
                                  int allocationPriority,boolean active) {}

    public record ReplenishmentRequest(@NotBlank @Size(max=50) String stockExitCode,
                                       @NotBlank String freezerId) {}
    public record ReplenishmentLineResponse(String id,String stockExitLineId,String productId,String productName,
                                             BigDecimal bottleQuantity) {}
    public record ReplenishmentResponse(String id,String replenishmentCode,String stockExitId,String stockExitCode,
                                        FreezerResponse freezer,String confirmedBy,Instant confirmedAt,
                                        List<ReplenishmentLineResponse> lines) {}

    public record FreezerStockResponse(String freezerId,String freezerCode,String salesPointId,String productId,
                                       String sku,String productName,BigDecimal onHand,BigDecimal reserved,
                                       BigDecimal available,long version) {}
    public record FreezerMovementResponse(String id,String freezerId,String productId,String productName,
                                          BigDecimal onHandDelta,BigDecimal reservedDelta,String movementType,
                                          String sourceType,String sourceId,String actor,Instant occurredAt) {}

    public record ReservationAllocation(String reservationId,String freezerId,String freezerCode,
                                        BigDecimal quantityBottles,String status) {}
    public record DrinkReservationResult(String orderItemId,String salesPointId,String productId,String status,
                                         BigDecimal totalQuantity,List<ReservationAllocation> allocations) {}
}
