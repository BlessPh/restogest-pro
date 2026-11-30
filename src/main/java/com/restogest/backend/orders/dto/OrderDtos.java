package com.restogest.backend.orders.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OrderDtos {private OrderDtos(){}
 public record TableRequest(@NotBlank String salesPointId,@NotBlank@Size(max=30)String number,@Min(1)Integer capacity,Boolean active){}
 public record TableResponse(String id,String salesPointId,String number,Integer capacity,boolean active,String status){}
 public record OpenTableSessionRequest(@Min(1)int guestCount,String serverId){}
 public record GuestsRequest(@Min(1)int guestCount,List<@NotBlank@Size(max=50)String>guestLabels){}
 public record ReassignServerRequest(@NotBlank String newServerId,@NotBlank@Size(max=255)String reason){}
 public record GuestResponse(String id,String label){}
 public record TableSessionResponse(String id,TableResponse table,int guestCount,List<GuestResponse>guests,
                                    String currentServerId,String status,Instant openedAt,Instant closedAt,String billId){}
 public record OrderItemRequest(@NotBlank String menuItemId,@NotNull@DecimalMin("0.001")BigDecimal quantity,
                                String guestId,@Size(max=5000)String instructions,List<String>optionIds){}
 public record OrderItemPatchRequest(@DecimalMin("0.001")BigDecimal quantity,String guestId,
                                     @Size(max=5000)String instructions,List<String>optionIds){}
 public record OrderRequest(@NotEmpty List<@Valid OrderItemRequest>items,@Size(max=500)String note){}
 public record SubmitOrderRequest(Long expectedVersion){}
 public record CancelRequest(@NotBlank@Size(max=255)String reason){}
 public record OrderOptionResponse(String optionId,String label,BigDecimal priceDelta){}
 public record OrderItemResponse(String id,String menuItemId,String menuItemName,String guestId,BigDecimal quantity,
                                 String instructions,String status,BigDecimal unitPrice,BigDecimal optionDelta,
                                 BigDecimal lineTotal,String currencyCode,List<OrderOptionResponse>options){}
 public record OrderResponse(String id,String orderNumber,String tableSessionId,String createdByServerId,
                             String currentServerId,String status,String note,long version,Instant createdAt,
                             Instant submittedAt,List<OrderItemResponse>items,BigDecimal estimatedTotal,String currencyCode){}
 public record BillOrderSummary(String orderId,String orderNumber,BigDecimal subtotal){}
 public record BillDetail(String id,String billNumber,String tableSessionId,String tableId,String responsibleServerId,
                          String status,String currencyCode,List<BillOrderSummary>orders,BigDecimal totalAmount,
                          BigDecimal paidAmount,BigDecimal remainingAmount){}
}
