package com.restogest.backend.cash.dto;import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.math.BigDecimal;import java.time.Instant;import java.util.List;
public final class CashDtos{private CashDtos(){}
 public record CashRegisterRequest(@NotBlank@Size(max=40)String code,@NotBlank@Size(max=120)String name,@NotBlank String salesPointId,Boolean active){}
 public record CashRegisterResponse(String id,String code,String name,String salesPointId,boolean active){}
 public record CurrencyAmount(@NotBlank@Pattern(regexp="[A-Z]{3}")String currencyCode,@NotNull@DecimalMin("0.00")BigDecimal amount){}
 public record OpenCashSessionRequest(@NotBlank String cashRegisterId,List<@Valid CurrencyAmount>openingFunds,@Size(max=255)String note){}
 public record CashSessionResponse(String id,CashRegisterResponse cashRegister,String cashierId,String status,Instant openedAt,Instant closedAt){}
 public record CashMovementRequest(@NotBlank String cashSessionId,@Pattern(regexp="IN|OUT")String type,@NotBlank@Size(max=40)String reason,@NotNull@DecimalMin("0.01")BigDecimal amount,@NotBlank@Pattern(regexp="[A-Z]{3}")String currencyCode,String relatedPersonId,@Size(max=500)String note){}
 public record CashMovementResponse(String id,String cashSessionId,String type,String reason,BigDecimal amount,String currencyCode,String performedBy,String sourceType,String sourceId,Instant createdAt){}
 public record CountedAmount(@NotBlank@Pattern(regexp="[A-Z]{3}")String currencyCode,@NotNull@DecimalMin("0.00")BigDecimal amount){}
 public record CloseCashSessionRequest(@NotEmpty List<@Valid CountedAmount>counted,@Size(max=500)String note){}
 public record CashClosureResponse(String id,String currencyCode,BigDecimal expectedAmount,BigDecimal countedAmount,BigDecimal variance,Instant closedAt){}
 public record ExchangeRateRequest(@NotBlank@Pattern(regexp="[A-Z]{3}")String fromCurrency,@NotBlank@Pattern(regexp="[A-Z]{3}")String toCurrency,@NotNull@DecimalMin("0.00000001")BigDecimal rate,Instant validFrom){}
 public record ExchangeRateResponse(String id,String fromCurrency,String toCurrency,BigDecimal rate,Instant validFrom,Instant validTo){}
 public record PaymentLineRequest(@NotBlank@Pattern(regexp="[A-Z]{3}")String currencyCode,@NotNull@DecimalMin("0.01")BigDecimal amount,@NotBlank@Size(max=30)String method,String exchangeRateId){}
 public record BillPaymentRequest(@NotBlank String cashSessionId,@NotEmpty List<@Valid PaymentLineRequest>payments){}
 public record PaymentLineResponse(String id,BigDecimal amount,String currencyCode,String method,String exchangeRateId,BigDecimal convertedAmount){}
 public record BillPaymentResponse(String billId,String billStatus,String billCurrency,BigDecimal billTotal,BigDecimal totalPaidBillCurrency,BigDecimal remainingAmount,List<PaymentLineResponse>payments){}
 public record CurrencyBalanceResponse(String currencyCode,BigDecimal balance,long version){}
 public record DefaultCurrencyRequest(@NotBlank@Pattern(regexp="[A-Z]{3}")String currencyCode){}
}
