package com.restogest.backend.inventory.service;

import static com.restogest.backend.inventory.dto.InventoryDtos.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.common.util.RequestHasher;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.inventory.repository.InventoryRepository.ProductUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private final InventoryRepository repository;
    private final RequestHasher hasher;

    public InventoryService(InventoryRepository repository, RequestHasher hasher) {
        this.repository = repository;
        this.hasher = hasher;
    }

    @Transactional(readOnly = true) public Page<CategoryResponse> categories(Pageable p) { return repository.categories(page(p)); }
    @Transactional public CategoryResponse createCategory(CategoryRequest r) { return repository.createCategory(r); }
    @Transactional(readOnly = true) public Page<UnitResponse> units(Pageable p) { return repository.units(page(p)); }
    @Transactional public UnitResponse createUnit(UnitRequest r) { return repository.createUnit(r); }
    @Transactional(readOnly = true) public Page<ProductResponse> products(Pageable p) { return repository.products(page(p)); }
    @Transactional(readOnly = true) public ProductResponse product(long id) { return repository.product(id); }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        long productId = repository.createProduct(request);
        repository.replaceConversions(productId, List.of());
        return repository.product(productId);
    }

    @Transactional
    public ProductResponse updateProduct(long productId, ProductRequest request) {
        if (repository.hasMovements(productId) && repository.baseUnitId(productId) != id(request.baseUnitId())) {
            throw conflict("BASE_UNIT_IMMUTABLE", "L'unité de base ne peut plus changer après un mouvement");
        }
        repository.updateProduct(productId, request);
        return repository.product(productId);
    }

    @Transactional
    public List<ConversionResponse> setConversions(long productId, ConversionsRequest request) {
        repository.replaceConversions(productId, request.conversions());
        return repository.conversions(productId);
    }

    @Transactional(readOnly = true)
    public Page<StockEntryResponse> entries(Long warehouseId, Pageable pageable, String username) {
        requireScopeForUnfilteredList(username, warehouseId);
        if (warehouseId != null) requireWarehouseAccess(username, warehouseId);
        return repository.entries(warehouseId, page(pageable));
    }

    @Transactional(readOnly = true)
    public StockEntryResponse entry(long entryId, String username) {
        StockEntryResponse response = repository.entry(entryId);
        requireWarehouseAccess(username, id(response.warehouseId()));
        return response;
    }

    @Transactional
    public StockEntryResponse createEntry(StockEntryRequest request, String key, String username) {
        requireKey(key);
        long warehouseId = id(request.warehouseId());
        requireWarehouseAccess(username, warehouseId);
        requireWarehouse(warehouseId);
        String hash = hasher.hash(request);
        var claim = repository.claimIdempotency(key,"CREATE_STOCK_ENTRY",hash);
        verifyClaim(claim.requestHash(),hash);
        if (claim.resourceId() != null) return repository.entry(claim.resourceId());

        long actorId = repository.userId(username);
        Instant now = Instant.now();
        long entryId = repository.insertEntry(code("ENT", now), warehouseId, actorId, now, key, hash, request.note());
        for (StockEntryLineRequest line : request.lines()) {
            ProductUnit productUnit = requiredProductUnit(line.productId(), line.unitId());
            BigDecimal base = line.quantity().multiply(productUnit.factor());
            long lineId = repository.insertEntryLine(entryId, productUnit.productId(), line.quantity(),
                productUnit.unitId(), productUnit.factor(), base, line.unitCost());
            repository.lockBalance(warehouseId, productUnit.productId());
            repository.addBalance(warehouseId, productUnit.productId(), base);
            repository.movement(warehouseId, productUnit.productId(), base, "ENTRY", "STOCK_ENTRY_LINE", lineId, actorId, now);
        }
        repository.completeIdempotency(key,"CREATE_STOCK_ENTRY","STOCK_ENTRY",entryId);
        return repository.entry(entryId);
    }

    @Transactional(readOnly = true)
    public Page<StockExitResponse> exits(Long warehouseId, String status, Pageable pageable, String username) {
        requireScopeForUnfilteredList(username, warehouseId);
        if (warehouseId != null) requireWarehouseAccess(username, warehouseId);
        return repository.exits(warehouseId, status, page(pageable));
    }

    @Transactional(readOnly = true)
    public StockExitResponse exit(long exitId, String username) {
        StockExitResponse response = repository.exit(exitId);
        requireWarehouseAccess(username, id(response.warehouseId()));
        return response;
    }

    @Transactional
    public StockExitResponse createExit(StockExitRequest request, String key, String username) {
        requireKey(key);
        long warehouseId = id(request.warehouseId());
        requireWarehouseAccess(username, warehouseId);
        requireWarehouse(warehouseId);
        String hash = hasher.hash(request);
        var claim = repository.claimIdempotency(key,"CREATE_STOCK_EXIT",hash);
        verifyClaim(claim.requestHash(),hash);
        if (claim.resourceId() != null) return repository.exit(claim.resourceId());

        long actorId = repository.userId(username);
        Instant now = Instant.now();
        long exitId = repository.insertExit(code("SOR", now), warehouseId, actorId, now,
            request.reason().trim().toUpperCase(java.util.Locale.ROOT), key, hash, request.note());
        for (StockExitLineRequest line : request.lines()) {
            ProductUnit productUnit = requiredProductUnit(line.productId(), line.unitId());
            validateDrinkExit(productUnit, line.quantity());
            BigDecimal base = line.quantity().multiply(productUnit.factor());
            repository.insertExitLine(exitId, productUnit.productId(), line.quantity(), productUnit.unitId(), productUnit.factor(), base);
        }
        repository.completeIdempotency(key,"CREATE_STOCK_EXIT","STOCK_EXIT",exitId);
        return repository.exit(exitId);
    }

    @Transactional
    public StockExitResponse validateExit(long exitId, ValidateExitRequest request, String key, String username) {
        requireKey(key);
        ValidateExitRequest normalizedRequest = request == null ? new ValidateExitRequest(null) : request;
        String hash = hasher.hash(normalizedRequest);
        String operation = "VALIDATE_STOCK_EXIT:" + exitId;
        var claim = repository.claimIdempotency(key,operation,hash);
        verifyClaim(claim.requestHash(),hash);
        if (claim.resourceId() != null) return repository.exit(claim.resourceId());
        var exit = repository.lockExit(exitId);
        if (exit == null) throw notFound("Sortie inconnue");
        requireWarehouseAccess(username, exit.warehouseId());
        if ("VALIDATED".equals(exit.status())) {
            repository.completeIdempotency(key,operation,"STOCK_EXIT",exitId);
            return repository.exit(exitId);
        }
        if (!"PENDING".equals(exit.status())) throw conflict("INVALID_STATE", "Cette sortie ne peut pas être validée");
        long actorId = repository.userId(username);
        Instant now = Instant.now();
        for (var line : repository.exitLines(exitId)) {
            repository.lockBalance(exit.warehouseId(), line.productId());
            BigDecimal available = repository.onHand(exit.warehouseId(), line.productId());
            if (available.compareTo(line.quantityBase()) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Stock physique insuffisant",
                    Map.of("productId", Long.toString(line.productId()), "requested", line.quantityBase().toPlainString(),
                        "available", available.toPlainString()));
            }
            repository.addBalance(exit.warehouseId(), line.productId(), line.quantityBase().negate());
            repository.movement(exit.warehouseId(), line.productId(), line.quantityBase().negate(),
                "EXIT", "STOCK_EXIT_LINE", line.id(), actorId, now);
        }
        repository.validateExit(exitId, actorId, now, normalizedRequest.note());
        repository.completeIdempotency(key,operation,"STOCK_EXIT",exitId);
        return repository.exit(exitId);
    }

    @Transactional(readOnly = true)
    public Page<StockBalanceResponse> stocks(Long warehouseId, Pageable pageable, String username) {
        requireScopeForUnfilteredList(username, warehouseId);
        if (warehouseId != null) requireWarehouseAccess(username, warehouseId);
        return repository.stocks(warehouseId, page(pageable));
    }

    @Transactional(readOnly = true)
    public ProductStockDetail productStock(long productId, Long warehouseId, String username) {
        requireScopeForUnfilteredList(username,warehouseId);
        if (warehouseId != null) requireWarehouseAccess(username,warehouseId);
        return repository.productStock(productId,warehouseId);
    }

    @Transactional(readOnly = true)
    public Page<StockMovementResponse> movements(Long warehouseId, Long productId, Pageable pageable, String username) {
        requireScopeForUnfilteredList(username, warehouseId);
        if (warehouseId != null) requireWarehouseAccess(username, warehouseId);
        return repository.movements(warehouseId, productId, page(pageable));
    }

    @Transactional
    public StockCorrectionResponse correct(StockCorrectionRequest request, String key, String username) {
        requireKey(key);
        long warehouseId = id(request.warehouseId());
        long productId = id(request.productId());
        requireWarehouseAccess(username, warehouseId);
        String hash = hasher.hash(request);
        var claim = repository.claimIdempotency(key,"CREATE_STOCK_CORRECTION",hash);
        verifyClaim(claim.requestHash(),hash);
        if (claim.resourceId() != null) return repository.correction(claim.resourceId());
        long actorId = repository.userId(username);
        Instant now = Instant.now();
        repository.lockBalance(warehouseId, productId);
        BigDecimal result = repository.onHand(warehouseId, productId).add(request.quantityDeltaBase());
        if (result.signum() < 0) throw conflict("INSUFFICIENT_STOCK", "Une correction ne peut pas rendre le stock négatif");
        long correctionId = repository.insertCorrection(code("COR", now), warehouseId, productId,
            request.quantityDeltaBase(), request.reason().trim(), actorId, now, key, hash);
        repository.addBalance(warehouseId, productId, request.quantityDeltaBase());
        repository.movement(warehouseId, productId, request.quantityDeltaBase(), "CORRECTION",
            "STOCK_CORRECTION", correctionId, actorId, now);
        repository.completeIdempotency(key,"CREATE_STOCK_CORRECTION","STOCK_CORRECTION",correctionId);
        return repository.correction(correctionId);
    }

    private void validateDrinkExit(ProductUnit product, BigDecimal quantity) {
        if (!"DRINK".equals(product.categoryCode())) return;
        if (!"CASE".equals(product.unitCode()) || (quantity.compareTo(new BigDecimal("0.5")) != 0
            && quantity.compareTo(BigDecimal.ONE) != 0)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_DRINK_EXIT",
                "Une boisson doit sortir par un casier ou un demi-casier");
        }
        BigDecimal bottles = quantity.multiply(product.factor()).stripTrailingZeros();
        if (bottles.scale() > 0) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_HALF_CASE",
            "Le demi-casier doit produire un nombre entier de bouteilles");
    }

    private ProductUnit requiredProductUnit(String productId, String unitId) {
        ProductUnit result = repository.productUnit(id(productId), id(unitId));
        if (result == null) throw notFound("Produit ou unité inconnu");
        if (result.factor() == null) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "MISSING_CONVERSION",
            "Aucune conversion n'est définie pour cette unité");
        return result;
    }

    private void requireWarehouseAccess(String username, long warehouseId) {
        if (repository.userHasRole(username, "ADMIN") || repository.userHasRole(username, "GERANT")
            || repository.userHasRole(username, "PROPRIETAIRE")) return;
        if (!repository.assignedToWarehouse(username, warehouseId))
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Utilisateur non affecté à ce dépôt");
    }
    private void requireScopeForUnfilteredList(String username, Long warehouseId) {
        if (warehouseId != null || repository.userHasRole(username,"ADMIN") || repository.userHasRole(username,"GERANT")
            || repository.userHasRole(username,"PROPRIETAIRE")) return;
        throw new ApiException(HttpStatus.BAD_REQUEST,"WAREHOUSE_FILTER_REQUIRED",
            "Le filtre warehouseId est obligatoire pour un utilisateur affecté à un dépôt");
    }
    private void requireWarehouse(long id) { if (!repository.warehouseExists(id)) throw notFound("Dépôt inconnu ou inactif"); }
    private void requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 100) throw new ApiException(HttpStatus.BAD_REQUEST,
            "IDEMPOTENCY_KEY_REQUIRED", "Un en-tête Idempotency-Key valide est obligatoire");
    }
    private void verifyClaim(String oldHash,String hash) { if (!oldHash.equals(hash)) throw idempotencyConflict(); }
    private ApiException idempotencyConflict() { return conflict("IDEMPOTENCY_CONFLICT", "Cette clé a déjà été utilisée avec un autre payload"); }
    private ApiException conflict(String code,String message) { return new ApiException(HttpStatus.CONFLICT,code,message); }
    private ApiException notFound(String message) { return new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND",message); }
    private static Pageable page(Pageable p) { return PageRequest.of(Math.max(0,p.getPageNumber()),Math.min(100,Math.max(1,p.getPageSize()))); }
    private static long id(String value) { try { return Long.parseLong(value); } catch (Exception e) { throw new IllegalArgumentException("Identifiant invalide"); } }
    private static String code(String prefix, Instant now) { return prefix + "-" + DATE.format(now) + "-" + UUID.randomUUID().toString().substring(0,8).toUpperCase(); }
}

