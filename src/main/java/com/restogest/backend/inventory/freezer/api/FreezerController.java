package com.restogest.backend.inventory.freezer.api;

import static com.restogest.backend.inventory.freezer.dto.FreezerDtos.*;

import com.restogest.backend.inventory.freezer.service.FreezerService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class FreezerController {
    private final FreezerService service;
    public FreezerController(FreezerService service){this.service=service;}

    @GetMapping("/freezers")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_PDV','BARMAN')")
    public Page<FreezerResponse> freezers(@RequestParam(required=false)Long salesPointId,Pageable page,Principal user){
        return service.list(salesPointId,page,user.getName());
    }

    @PostMapping("/freezers") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public FreezerResponse create(@Valid @RequestBody FreezerRequest request){return service.create(request);}

    @PutMapping("/freezers/{id}") @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public FreezerResponse update(@PathVariable long id,@Valid @RequestBody FreezerRequest request){return service.update(id,request);}

    @GetMapping("/inventory/freezer-replenishments")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_PDV','BARMAN')")
    public Page<ReplenishmentResponse> replenishments(@RequestParam(required=false)Long freezerId,Pageable page,Principal user){
        return service.replenishments(freezerId,page,user.getName());
    }

    @PostMapping("/inventory/freezer-replenishments") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('BARMAN')")
    public ReplenishmentResponse replenish(@RequestHeader("Idempotency-Key")String key,
                                            @Valid @RequestBody ReplenishmentRequest request,Principal user){
        return service.replenish(request,key,user.getName());
    }

    @GetMapping("/inventory/freezer-stocks")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_PDV','BARMAN')")
    public Page<FreezerStockResponse> stocks(@RequestParam(required=false)Long salesPointId,
                                             @RequestParam(required=false)Long freezerId,
                                             Pageable page,Principal user){
        return service.stocks(salesPointId,freezerId,page,user.getName());
    }

    @GetMapping("/inventory/freezer-movements")
    @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_PDV','BARMAN')")
    public Page<FreezerMovementResponse> movements(@RequestParam(required=false)Long freezerId,
                                                   Pageable page,Principal user){
        return service.movements(freezerId,page,user.getName());
    }
}
