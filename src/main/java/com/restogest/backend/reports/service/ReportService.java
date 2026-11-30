package com.restogest.backend.reports.service;

import com.restogest.backend.reports.repository.ReportRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReportService {
    private final ReportRepository repository;

    public ReportService(ReportRepository repository) {
        this.repository = repository;
    }

    public List<Map<String, Object>> sales(Instant from, Instant to, Long salesPointId) {
        return repository.sales(from, to, salesPointId);
    }

    public List<Map<String, Object>> employees(Instant from, Instant to, Long salesPointId) {
        return repository.employees(from, to, salesPointId);
    }

    public List<Map<String, Object>> stock(Long warehouseId) {
        return repository.stock(warehouseId);
    }

    public List<Map<String, Object>> stockMovements(Instant from, Instant to, Long warehouseId) {
        return repository.stockMovements(from, to, warehouseId);
    }

    public List<Map<String, Object>> cash(Instant from, Instant to, Long salesPointId) {
        return repository.cash(from, to, salesPointId);
    }

    public List<Map<String, Object>> currencies(Instant from, Instant to) {
        return repository.currencies(from, to);
    }
}
