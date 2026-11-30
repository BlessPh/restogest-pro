package com.restogest.backend.receipt.api;

import com.restogest.backend.receipt.service.ReceiptService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ReceiptController {
    private final ReceiptService service;

    public ReceiptController(ReceiptService service) {
        this.service = service;
    }

    @GetMapping(value = "/bills/{id}/receipt", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasRole('CAISSIER')")
    public ResponseEntity<byte[]> receipt(@PathVariable long id) {
        byte[] pdf = service.generate(id);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.inline().filename("ticket-" + id + ".pdf").build().toString())
            .contentLength(pdf.length)
            .body(pdf);
    }
}
