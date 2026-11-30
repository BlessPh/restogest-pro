package com.restogest.backend.inventory.api;

import static com.restogest.backend.inventory.dto.InventoryDtos.*;

import com.restogest.backend.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {
    private final InventoryService inventory;
    public InventoryController(InventoryService inventory) { this.inventory = inventory; }

    @GetMapping("/categories") public Page<CategoryResponse> categories(Pageable p) { return inventory.categories(p); }
    @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public CategoryResponse category(@Valid @RequestBody CategoryRequest r) { return inventory.createCategory(r); }

    @GetMapping("/units") public Page<UnitResponse> units(Pageable p) { return inventory.units(p); }
    @PostMapping("/units") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public UnitResponse unit(@Valid @RequestBody UnitRequest r) { return inventory.createUnit(r); }

    @GetMapping("/products") public Page<ProductResponse> products(Pageable p) { return inventory.products(p); }
    @GetMapping("/products/{id}") public ProductResponse product(@PathVariable long id) { return inventory.product(id); }
    @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public ProductResponse product(@Valid @RequestBody ProductRequest r) { return inventory.createProduct(r); }
    @PutMapping("/products/{id}") @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public ProductResponse product(@PathVariable long id,@Valid @RequestBody ProductRequest r) { return inventory.updateProduct(id,r); }
    @PutMapping("/products/{id}/units") @PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public List<ConversionResponse> conversions(@PathVariable long id,@Valid @RequestBody ConversionsRequest r) {
        return inventory.setConversions(id,r);
    }

    @GetMapping("/entries") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public Page<StockEntryResponse> entries(@RequestParam(required=false) Long warehouseId,Pageable p,Principal user) {
        return inventory.entries(warehouseId,p,user.getName());
    }
    @GetMapping("/entries/{id}") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public StockEntryResponse entry(@PathVariable long id,Principal user) { return inventory.entry(id,user.getName()); }
    @PostMapping("/entries") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('MAGASINIER','RESPONSABLE_DEPOT')")
    public StockEntryResponse entry(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody StockEntryRequest r,Principal user) {
        return inventory.createEntry(r,key,user.getName());
    }

    @GetMapping("/exits") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public Page<StockExitResponse> exits(@RequestParam(required=false) Long warehouseId,@RequestParam(required=false) String status,
                                         Pageable p,Principal user) { return inventory.exits(warehouseId,status,p,user.getName()); }
    @GetMapping("/exits/{id}") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public StockExitResponse exit(@PathVariable long id,Principal user) { return inventory.exit(id,user.getName()); }
    @PostMapping("/exits") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('MAGASINIER','RESPONSABLE_DEPOT')")
    public StockExitResponse exit(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody StockExitRequest r,Principal user) {
        return inventory.createExit(r,key,user.getName());
    }
    @PostMapping("/exits/{id}/validate") @PreAuthorize("hasRole('MAGASINIER')")
    public StockExitResponse validate(@PathVariable long id,@RequestHeader("Idempotency-Key") String key,
                                      @RequestBody(required=false) @Valid ValidateExitRequest r,Principal user) {
        return inventory.validateExit(id,r,key,user.getName());
    }

    @GetMapping("/stocks") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public Page<StockBalanceResponse> stocks(@RequestParam(required=false) Long warehouseId,Pageable p,Principal user) {
        return inventory.stocks(warehouseId,p,user.getName());
    }
    @GetMapping("/stocks/{productId}") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public ProductStockDetail productStock(@PathVariable long productId,@RequestParam(required=false) Long warehouseId,
                                           Principal user) {
        return inventory.productStock(productId,warehouseId,user.getName());
    }
    @GetMapping("/movements") @PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE','RESPONSABLE_DEPOT','MAGASINIER')")
    public Page<StockMovementResponse> movements(@RequestParam(required=false) Long warehouseId,
                                                  @RequestParam(required=false) Long productId,
                                                  Pageable p,Principal user) {
        return inventory.movements(warehouseId,productId,p,user.getName());
    }
    @PostMapping("/stocks/corrections") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('GERANT','RESPONSABLE_DEPOT')")
    public StockCorrectionResponse correct(@RequestHeader("Idempotency-Key") String key,
                                           @Valid @RequestBody StockCorrectionRequest r,Principal user) {
        return inventory.correct(r,key,user.getName());
    }
}
