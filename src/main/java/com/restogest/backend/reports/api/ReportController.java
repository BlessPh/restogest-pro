package com.restogest.backend.reports.api;

import com.restogest.backend.reports.service.ReportService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE')")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/sales")
    public List<Map<String, Object>> sales(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                           @RequestParam(required = false) Long salesPointId) {
        return service.sales(from, to, salesPointId);
    }

    @GetMapping({"/employees", "/sales/by-employee"})
    public List<Map<String, Object>> employees(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                               @RequestParam(required = false) Long salesPointId) {
        return service.employees(from, to, salesPointId);
    }

    @GetMapping({"/stock", "/inventory"})
    public List<Map<String, Object>> stock(@RequestParam(required = false) Long warehouseId) {
        return service.stock(warehouseId);
    }

    @GetMapping({"/stock-movements", "/inventory/movements"})
    public List<Map<String, Object>> stockMovements(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                                    @RequestParam(required = false) Long warehouseId) {
        return service.stockMovements(from, to, warehouseId);
    }

    @GetMapping("/cash")
    public List<Map<String, Object>> cash(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                          @RequestParam(required = false) Long salesPointId) {
        return service.cash(from, to, salesPointId);
    }

    @GetMapping("/currencies")
    public List<Map<String, Object>> currencies(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.currencies(from, to);
    }
}
