package com.restogest.backend.preparation.dto;
import jakarta.validation.constraints.*;import java.time.Instant;import java.util.List;
public final class PreparationDtos{private PreparationDtos(){}
 public record IssueRequest(@NotBlank@Size(max=255)String reason,@Size(max=500)String note){}
 public record PreparationItemResponse(String id,String orderItemId,String name,String quantity,String guestLabel,
  String instructions,List<String>options,String status,Instant startedAt,Instant readyAt,Instant servedAt){}
 public record PreparationTicketResponse(String id,String ticketNumber,String orderId,String stationType,String status,
  String tableId,String tableNumber,String serverId,Instant createdAt,Instant readyAt,List<PreparationItemResponse>items){}
 public record PreparationEventResponse(String id,String eventType,String previousStatus,String newStatus,String note,
  String actor,Instant createdAt){}
}
