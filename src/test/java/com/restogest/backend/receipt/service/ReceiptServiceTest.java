package com.restogest.backend.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.restogest.backend.receipt.repository.ReceiptRepository;
import com.restogest.backend.receipt.repository.ReceiptRepository.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReceiptServiceTest {
    @Test
    void generatesPdfForPaidBill() {
        ReceiptRepository repository = mock(ReceiptRepository.class);
        when(repository.receipt(1)).thenReturn(new ReceiptData(
            new ReceiptHeader(1, "FAC-1", "PAID", "USD", new BigDecimal("12.50"),
                new BigDecimal("12.50"), Instant.now(), "Bar", "T1", "RESTOGEST PRO"),
            List.of(new ReceiptLine("Poulet", BigDecimal.ONE, new BigDecimal("12.50"))),
            List.of(new ReceiptPayment(new BigDecimal("12.50"), "USD", "CASH"))));

        byte[] pdf = new ReceiptService(repository).generate(1);

        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(pdf.length).isGreaterThan(500);
    }
}
