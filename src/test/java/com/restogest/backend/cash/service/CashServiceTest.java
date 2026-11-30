package com.restogest.backend.cash.service;

import static com.restogest.backend.cash.dto.CashDtos.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.restogest.backend.cash.repository.CashRepository;
import com.restogest.backend.cash.repository.CashRepository.BillRow;
import com.restogest.backend.cash.repository.CashRepository.CashSessionRow;
import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.common.util.RequestHasher;
import com.restogest.backend.inventory.freezer.repository.FreezerRepository;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.inventory.repository.InventoryRepository.IdempotencyClaim;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CashServiceTest {
    private CashRepository cash;
    private InventoryRepository users;
    private CashService service;

    @BeforeEach
    void setUp() {
        cash = mock(CashRepository.class);
        users = mock(InventoryRepository.class);
        service = new CashService(cash, users, mock(FreezerRepository.class), new RequestHasher());
        when(users.userHasRole("cashier", "ADMIN")).thenReturn(true);
        when(users.userId("cashier")).thenReturn(7L);
        when(cash.lockBill(1)).thenReturn(new BillRow(1, 2, 1, "OPEN", "USD", new BigDecimal("100.00"), BigDecimal.ZERO));
        when(cash.lockSession(3)).thenReturn(new CashSessionRow(3, 4, 7, "OPEN", Instant.now(), null));
        when(cash.register(4)).thenReturn(new CashRegisterResponse("4", "MAIN", "Caisse", "1", true));
        when(users.claimIdempotency(anyString(), eq("PAY_BILL:1"), anyString()))
            .thenAnswer(invocation -> new IdempotencyClaim(invocation.getArgument(2), null));
        when(cash.insertBatch(eq(1L), eq(3L), eq(7L), anyString(), anyString(), any())).thenReturn(10L);
        when(cash.insertPayment(anyLong(), anyLong(), anyLong(), anyLong(), any(), any(), any(), any())).thenReturn(11L);
        when(cash.paymentResponse(10)).thenReturn(mock(BillPaymentResponse.class));
    }

    @Test
    void convertsForeignPaymentAndTruncatesToTwoDecimals() {
        when(cash.rate(9)).thenReturn(new ExchangeRateResponse(
            "9", "CDF", "USD", new BigDecimal("0.000401"), Instant.now().minusSeconds(60), null));
        BillPaymentRequest request = new BillPaymentRequest("3", List.of(
            new PaymentLineRequest("CDF", new BigDecimal("249350.00"), "CASH", "9")));

        service.pay(1, request, "pay-1", "cashier");

        verify(cash).insertPayment(eq(10L), eq(1L), eq(3L), eq(7L),
            argThat(line -> line.amount().compareTo(new BigDecimal("249350.00")) == 0),
            eq(9L), eq(new BigDecimal("99.98")), any());
        verify(cash).insertMovement(eq(3L), eq("IN"), eq("SALE_PAYMENT"),
            eq(new BigDecimal("249350.00")), eq("CDF"), eq(7L), isNull(), eq("BILL_PAYMENT"), eq(11L),
            isNull(), isNull(), isNull(), any());
    }

    @Test
    void rejectsOverpaymentBeforeWritingPayment() {
        BillPaymentRequest request = new BillPaymentRequest("3", List.of(
            new PaymentLineRequest("USD", new BigDecimal("100.01"), "CASH", null)));

        assertThatThrownBy(() -> service.pay(1, request, "pay-2", "cashier"))
            .isInstanceOfSatisfying(ApiException.class, exception ->
                org.assertj.core.api.Assertions.assertThat(exception.code()).isEqualTo("OVERPAYMENT"));
        verify(cash, never()).insertBatch(anyLong(), anyLong(), anyLong(), anyString(), anyString(), any());
    }
}
