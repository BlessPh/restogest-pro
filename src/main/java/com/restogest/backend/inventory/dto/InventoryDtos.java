package com.restogest.backend.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class InventoryDtos {
    private InventoryDtos() {}

    public record CategoryRequest(@NotBlank @Size(max = 40) String code,
                                  @NotBlank @Size(max = 100) String name,
                                  Boolean active) {}
    public record CategoryResponse(String id, String code, String name, boolean active) {}

    public record UnitRequest(@NotBlank @Size(max = 20) String code,
                              @NotBlank @Size(max = 60) String label,
                              @NotBlank String dimension) {}
    public record UnitResponse(String id, String code, String label, String dimension) {}

    public record ProductRequest(@NotBlank @Size(max = 60) String sku,
                                 @NotBlank @Size(max = 180) String name,
                                 @NotBlank String categoryId,
                                 @NotBlank String baseUnitId,
                                 @DecimalMin(value = "0.0", inclusive = true) BigDecimal minAlertQuantity,
                                 Boolean active) {}
    public record ProductResponse(String id, String sku, String name, CategoryResponse category,
                                  UnitResponse baseUnit, BigDecimal minAlertQuantity, boolean active) {}

    public record ConversionLine(@NotBlank String unitId,
                                 @NotNull @DecimalMin(value = "0.000001") BigDecimal factorToBase) {}
    public record ConversionsRequest(@NotEmpty List<@Valid ConversionLine> conversions) {}
    public record ConversionResponse(String unitId, String unitCode, BigDecimal factorToBase) {}

    public record StockEntryLineRequest(@NotBlank String productId,
                                        @NotNull @DecimalMin(value = "0.000001") BigDecimal quantity,
                                        @NotBlank String unitId,
                                        @DecimalMin(value = "0.0", inclusive = true) BigDecimal unitCost) {}
    public record StockEntryRequest(@NotBlank String warehouseId, @Size(max = 500) String note,
                                    @NotEmpty List<@Valid StockEntryLineRequest> lines) {}
    public record StockEntryLineResponse(String id, String productId, String productName,
                                         BigDecimal quantity, String unitCode, BigDecimal factorSnapshot,
                                         BigDecimal quantityBase, BigDecimal unitCost) {}
    public record StockEntryResponse(String id, String labelCode, String warehouseId, String status,
                                     String enteredBy, Instant entryAt, String note,
                                     List<StockEntryLineResponse> lines) {}

    public record StockExitLineRequest(@NotBlank String productId,
                                       @NotNull @DecimalMin(value = "0.000001") BigDecimal quantity,
                                       @NotBlank String unitId) {}
    public record StockExitRequest(@NotBlank String warehouseId, @NotBlank @Size(max = 40) String reason,
                                   @Size(max = 500) String note,
                                   @NotEmpty List<@Valid StockExitLineRequest> lines) {}
    public record ValidateExitRequest(@Size(max = 500) String note) {}
    public record StockExitLineResponse(String id, String productId, String productName,
                                        BigDecimal quantity, String unitCode, BigDecimal factorSnapshot,
                                        BigDecimal quantityBase) {}
    public record StockExitResponse(String id, String exitCode, String warehouseId, String status,
                                    String createdBy, String validatedBy, Instant createdAt, Instant exitAt,
                                    String reason, String note, List<StockExitLineResponse> lines) {}

    public record StockBalanceResponse(String warehouseId, String productId, String sku, String productName,
                                       BigDecimal onHandBase, String baseUnitCode, BigDecimal minAlertQuantity,
                                       long version) {}
    public record ProductStockDetail(String productId, String sku, String productName, String baseUnitCode,
                                     List<StockBalanceResponse> warehouses, BigDecimal totalOnHandBase) {}

    public record StockMovementResponse(String id, String warehouseId, String productId, String productName,
                                        BigDecimal quantityDeltaBase, String movementType, String sourceType,
                                        String sourceId, String actor, Instant occurredAt) {}

    public record StockCorrectionRequest(@NotBlank String warehouseId, @NotBlank String productId,
                                         @NotNull BigDecimal quantityDeltaBase,
                                         @NotBlank @Size(max = 255) String reason) {
        public StockCorrectionRequest {
            if (quantityDeltaBase != null && quantityDeltaBase.signum() == 0) {
                throw new IllegalArgumentException("La correction ne peut pas être nulle");
            }
        }
    }
    public record StockCorrectionResponse(String id, String correctionCode, String warehouseId,
                                           String productId, BigDecimal quantityDeltaBase, String reason,
                                           String performedBy, Instant occurredAt) {}
}
