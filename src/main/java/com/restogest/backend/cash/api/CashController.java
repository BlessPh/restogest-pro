package com.restogest.backend.cash.api;

import static com.restogest.backend.cash.dto.CashDtos.*;

import com.restogest.backend.cash.service.CashService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class CashController {
    private final CashService service;

    public CashController(CashService service) {
        this.service = service;
    }

    @GetMapping("/cash/registers")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','CAISSIER')")
    public Page<CashRegisterResponse> registers(Pageable pageable) {
        return service.registers(pageable);
    }

    @PostMapping("/cash/registers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public CashRegisterResponse createRegister(@Valid @RequestBody CashRegisterRequest request) {
        return service.createRegister(request);
    }

    @PutMapping("/cash/registers/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public CashRegisterResponse updateRegister(@PathVariable long id, @Valid @RequestBody CashRegisterRequest request) {
        return service.updateRegister(id, request);
    }

    @GetMapping("/cash/registers/{id}/balances")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','CAISSIER')")
    public List<CurrencyBalanceResponse> balances(@PathVariable long id) {
        return service.balances(id);
    }

    @PostMapping("/cash/sessions/open")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CAISSIER','GERANT')")
    public CashSessionResponse open(@RequestHeader("Idempotency-Key") String key,
                                    @Valid @RequestBody OpenCashSessionRequest request,
                                    Principal principal) {
        return service.open(request, key, principal.getName());
    }

    @PostMapping("/cash/sessions/{id}/close")
    @PreAuthorize("hasAnyRole('CAISSIER','GERANT')")
    public List<CashClosureResponse> close(@PathVariable long id,
                                           @Valid @RequestBody CloseCashSessionRequest request,
                                           Principal principal) {
        return service.close(id, request, principal.getName());
    }

    @GetMapping("/cash/movements")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','CAISSIER')")
    public Page<CashMovementResponse> movements(@RequestParam(required = false) Long cashSessionId,
                                                @RequestParam(required = false) String currencyCode,
                                                Pageable pageable) {
        return service.movements(cashSessionId, currencyCode, pageable);
    }

    @PostMapping("/cash/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CAISSIER','GERANT')")
    public CashMovementResponse movement(@RequestHeader("Idempotency-Key") String key,
                                         @Valid @RequestBody CashMovementRequest request,
                                         Principal principal) {
        return service.movement(request, key, principal.getName());
    }

    @GetMapping({"/exchange-rates", "/cash/exchange-rates"})
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','CAISSIER')")
    public Page<ExchangeRateResponse> rates(Pageable pageable) {
        return service.rates(pageable);
    }

    @PostMapping({"/exchange-rates", "/cash/exchange-rates"})
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public ExchangeRateResponse rate(@Valid @RequestBody ExchangeRateRequest request, Principal principal) {
        return service.addRate(request, principal.getName());
    }

    @PostMapping("/bills/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CAISSIER','GERANT')")
    public BillPaymentResponse pay(@PathVariable long id,
                                   @RequestHeader("Idempotency-Key") String key,
                                   @Valid @RequestBody BillPaymentRequest request,
                                   Principal principal) {
        return service.pay(id, request, key, principal.getName());
    }

    @PutMapping("/settings/default-currency")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void defaultCurrency(@Valid @RequestBody DefaultCurrencyRequest request, Principal principal) {
        service.defaultCurrency(request, principal.getName());
    }
}
