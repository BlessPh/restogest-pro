package com.restogest.backend.inventory.repository;

import static com.restogest.backend.inventory.dto.InventoryDtos.*;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class InventoryRepository {
    private final JdbcTemplate jdbc;

    public InventoryRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Page<CategoryResponse> categories(Pageable pageable) {
        long total = count("product_categories");
        List<CategoryResponse> content = jdbc.query("""
            SELECT id,code,name,active FROM product_categories
            ORDER BY code LIMIT ? OFFSET ?
            """, (rs, row) -> new CategoryResponse(s(rs.getLong("id")), rs.getString("code"),
            rs.getString("name"), rs.getBoolean("active")), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(content, pageable, total);
    }

    public CategoryResponse createCategory(CategoryRequest request) {
        long id = insert("INSERT INTO product_categories(code,name,active) VALUES(?,?,?)",
            upper(request.code()), request.name().trim(), request.active() == null || request.active());
        return category(id);
    }

    public Page<UnitResponse> units(Pageable pageable) {
        long total = count("units");
        List<UnitResponse> content = jdbc.query("SELECT id,code,label,dimension FROM units ORDER BY code LIMIT ? OFFSET ?",
            (rs, row) -> new UnitResponse(s(rs.getLong("id")), rs.getString("code"), rs.getString("label"),
                rs.getString("dimension")), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(content, pageable, total);
    }

    public UnitResponse createUnit(UnitRequest request) {
        long id = insert("INSERT INTO units(code,label,dimension) VALUES(?,?,?)",
            upper(request.code()), request.label().trim(), upper(request.dimension()));
        return unit(id);
    }

    public Page<ProductResponse> products(Pageable pageable) {
        long total = count("products");
        List<ProductResponse> content = jdbc.query(productSelect() + " ORDER BY p.name LIMIT ? OFFSET ?",
            (rs, row) -> product(rs), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(content, pageable, total);
    }

    public ProductResponse product(long id) {
        return jdbc.queryForObject(productSelect() + " WHERE p.id=?", (rs, row) -> product(rs), id);
    }

    public long createProduct(ProductRequest request) {
        return insert("""
            INSERT INTO products(sku,category_id,name,base_unit_id,active,min_alert_qty)
            VALUES(?,?,?,?,?,?)
            """, upper(request.sku()), id(request.categoryId()), request.name().trim(), id(request.baseUnitId()),
            request.active() == null || request.active(), request.minAlertQuantity());
    }

    public void updateProduct(long productId, ProductRequest request) {
        jdbc.update("""
            UPDATE products SET sku=?,category_id=?,name=?,base_unit_id=?,active=?,min_alert_qty=?,version=version+1
            WHERE id=?
            """, upper(request.sku()), id(request.categoryId()), request.name().trim(), id(request.baseUnitId()),
            request.active() == null || request.active(), request.minAlertQuantity(), productId);
    }

    public boolean hasMovements(long productId) {
        Integer result = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM stock_movements WHERE product_id=?)",
            Integer.class, productId);
        return result != null && result == 1;
    }

    public long baseUnitId(long productId) {
        return jdbc.queryForObject("SELECT base_unit_id FROM products WHERE id=?", Long.class, productId);
    }

    public void replaceConversions(long productId, List<ConversionLine> conversions) {
        jdbc.update("DELETE FROM product_unit_conversions WHERE product_id=?", productId);
        long baseUnitId = baseUnitId(productId);
        jdbc.update("INSERT INTO product_unit_conversions(product_id,unit_id,factor_to_base) VALUES(?,?,1)",
            productId, baseUnitId);
        for (ConversionLine conversion : conversions) {
            long unitId = id(conversion.unitId());
            if (unitId == baseUnitId) continue;
            jdbc.update("INSERT INTO product_unit_conversions(product_id,unit_id,factor_to_base) VALUES(?,?,?)",
                productId, unitId, conversion.factorToBase());
        }
    }

    public List<ConversionResponse> conversions(long productId) {
        return jdbc.query("""
            SELECT c.unit_id,u.code,c.factor_to_base FROM product_unit_conversions c
            JOIN units u ON u.id=c.unit_id WHERE c.product_id=? ORDER BY u.code
            """, (rs, row) -> new ConversionResponse(s(rs.getLong(1)), rs.getString(2), rs.getBigDecimal(3)), productId);
    }

    public ProductUnit productUnit(long productId, long unitId) {
        try {
            return jdbc.queryForObject("""
                SELECT p.id,p.name,pc.code category_code,p.base_unit_id,u.code unit_code,
                       CASE WHEN p.base_unit_id=? THEN 1 ELSE c.factor_to_base END factor
                FROM products p JOIN product_categories pc ON pc.id=p.category_id
                JOIN units u ON u.id=?
                LEFT JOIN product_unit_conversions c ON c.product_id=p.id AND c.unit_id=?
                WHERE p.id=? AND p.active=TRUE
                """, (rs, row) -> new ProductUnit(rs.getLong("id"), rs.getString("name"),
                rs.getString("category_code"), rs.getLong("base_unit_id"), unitId,
                rs.getString("unit_code"), rs.getBigDecimal("factor")), unitId, unitId, unitId, productId);
        } catch (EmptyResultDataAccessException exception) {
            return null;
        }
    }

    public long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM users WHERE username=?", Long.class, username);
    }

    public boolean userHasRole(String username, String role) {
        Integer result = jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM users u JOIN user_roles ur ON ur.user_id=u.id
            JOIN roles r ON r.id=ur.role_id WHERE u.username=? AND r.code=?)
            """, Integer.class, username, role);
        return result != null && result == 1;
    }

    public boolean assignedToWarehouse(String username, long warehouseId) {
        Integer result = jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM users u JOIN user_assignments a ON a.user_id=u.id
            WHERE u.username=? AND a.target_type='WAREHOUSE' AND a.target_id=?)
            """, Integer.class, username, warehouseId);
        return result != null && result == 1;
    }

    public boolean warehouseExists(long warehouseId) {
        Integer result = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM warehouses WHERE id=? AND active=TRUE)",
            Integer.class, warehouseId);
        return result != null && result == 1;
    }

    public ExistingOperation existingEntry(String key) {
        return existing("SELECT id,request_hash FROM stock_entries WHERE idempotency_key=?", key);
    }

    public IdempotencyClaim claimIdempotency(String key, String operation, String hash) {
        jdbc.update("""
            INSERT IGNORE INTO idempotency_records(idempotency_key,operation,request_hash,created_at)
            VALUES(?,?,?,CURRENT_TIMESTAMP(6))
            """, key, operation, hash);
        return jdbc.queryForObject("""
            SELECT request_hash,resource_id FROM idempotency_records
            WHERE idempotency_key=? AND operation=? FOR UPDATE
            """, (rs,row) -> new IdempotencyClaim(rs.getString(1), (Long)rs.getObject(2)), key, operation);
    }

    public void completeIdempotency(String key, String operation, String resourceType, long resourceId) {
        jdbc.update("""
            UPDATE idempotency_records SET resource_type=?,resource_id=?
            WHERE idempotency_key=? AND operation=?
            """, resourceType, resourceId, key, operation);
    }

    public long insertEntry(String code, long warehouseId, long userId, Instant at, String key, String hash, String note) {
        return insert("""
            INSERT INTO stock_entries(label_code,warehouse_id,entered_by,entry_at,status,idempotency_key,request_hash,note)
            VALUES(?,?,?,?,'VALIDATED',?,?,?)
            """, code, warehouseId, userId, Timestamp.from(at), key, hash, note);
    }

    public long insertEntryLine(long entryId, long productId, BigDecimal quantity, long unitId,
                                BigDecimal factor, BigDecimal base, BigDecimal cost) {
        return insert("""
            INSERT INTO stock_entry_lines(entry_id,product_id,quantity,unit_id,factor_snapshot,quantity_base,unit_cost)
            VALUES(?,?,?,?,?,?,?)
            """, entryId, productId, quantity, unitId, factor, base, cost);
    }

    public ExistingOperation existingExit(String key) {
        return existing("SELECT id,request_hash FROM stock_exits WHERE idempotency_key=?", key);
    }

    public long insertExit(String code, long warehouseId, long userId, Instant at, String reason,
                           String key, String hash, String note) {
        return insert("""
            INSERT INTO stock_exits(exit_code,warehouse_id,created_by,created_at,reason,status,idempotency_key,request_hash,note)
            VALUES(?,?,?,?,?,'PENDING',?,?,?)
            """, code, warehouseId, userId, Timestamp.from(at), reason, key, hash, note);
    }

    public long insertExitLine(long exitId, long productId, BigDecimal quantity, long unitId,
                               BigDecimal factor, BigDecimal base) {
        return insert("""
            INSERT INTO stock_exit_lines(exit_id,product_id,quantity,unit_id,factor_snapshot,quantity_base)
            VALUES(?,?,?,?,?,?)
            """, exitId, productId, quantity, unitId, factor, base);
    }

    public ExitHeader lockExit(long exitId) {
        try {
            return jdbc.queryForObject("SELECT id,warehouse_id,status FROM stock_exits WHERE id=? FOR UPDATE",
                (rs, row) -> new ExitHeader(rs.getLong(1), rs.getLong(2), rs.getString(3)), exitId);
        } catch (EmptyResultDataAccessException exception) { return null; }
    }

    public List<ExitLine> exitLines(long exitId) {
        return jdbc.query("SELECT id,product_id,quantity_base FROM stock_exit_lines WHERE exit_id=? ORDER BY id",
            (rs, row) -> new ExitLine(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3)), exitId);
    }

    public void validateExit(long exitId, long validatorId, Instant at, String validationNote) {
        jdbc.update("""
            UPDATE stock_exits SET status='VALIDATED',validated_by=?,exit_at=?,
            note=CASE WHEN ? IS NULL OR ?='' THEN note ELSE ? END WHERE id=?
            """, validatorId, Timestamp.from(at), validationNote, validationNote, validationNote, exitId);
    }

    public void lockBalance(long warehouseId, long productId) {
        jdbc.update("INSERT IGNORE INTO stock_balances(warehouse_id,product_id,on_hand_base,version) VALUES(?,?,0,0)",
            warehouseId, productId);
        jdbc.queryForObject("SELECT version FROM stock_balances WHERE warehouse_id=? AND product_id=? FOR UPDATE",
            Long.class, warehouseId, productId);
    }

    public BigDecimal onHand(long warehouseId, long productId) {
        return jdbc.queryForObject("SELECT on_hand_base FROM stock_balances WHERE warehouse_id=? AND product_id=?",
            BigDecimal.class, warehouseId, productId);
    }

    public void addBalance(long warehouseId, long productId, BigDecimal delta) {
        jdbc.update("""
            UPDATE stock_balances SET on_hand_base=on_hand_base+?,version=version+1
            WHERE warehouse_id=? AND product_id=?
            """, delta, warehouseId, productId);
    }

    public void movement(long warehouseId, long productId, BigDecimal delta, String type,
                         String sourceType, long sourceId, long actorId, Instant at) {
        jdbc.update("""
            INSERT INTO stock_movements(warehouse_id,product_id,quantity_delta_base,movement_type,
            source_type,source_line_id,actor_user_id,occurred_at) VALUES(?,?,?,?,?,?,?,?)
            """, warehouseId, productId, delta, type, sourceType, sourceId, actorId, Timestamp.from(at));
    }

    public Page<StockBalanceResponse> stocks(Long warehouseId, Pageable pageable) {
        String where = warehouseId == null ? "" : " WHERE b.warehouse_id=?";
        Object[] countArgs = warehouseId == null ? new Object[]{} : new Object[]{warehouseId};
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM stock_balances b" + where, Long.class, countArgs);
        String sql = """
            SELECT b.warehouse_id,b.product_id,p.sku,p.name,b.on_hand_base,u.code,p.min_alert_qty,b.version
            FROM stock_balances b JOIN products p ON p.id=b.product_id JOIN units u ON u.id=p.base_unit_id
            """ + where + " ORDER BY p.name LIMIT ? OFFSET ?";
        Object[] args = warehouseId == null
            ? new Object[]{pageable.getPageSize(), pageable.getOffset()}
            : new Object[]{warehouseId, pageable.getPageSize(), pageable.getOffset()};
        List<StockBalanceResponse> content = jdbc.query(sql, (rs, row) -> new StockBalanceResponse(
            s(rs.getLong(1)), s(rs.getLong(2)), rs.getString(3), rs.getString(4), rs.getBigDecimal(5),
            rs.getString(6), rs.getBigDecimal(7), rs.getLong(8)), args);
        return new PageImpl<>(content, pageable, total);
    }

    public ProductStockDetail productStock(long productId, Long warehouseId) {
        String where = warehouseId == null ? " WHERE b.product_id=?" : " WHERE b.product_id=? AND b.warehouse_id=?";
        Object[] args = warehouseId == null ? new Object[]{productId} : new Object[]{productId,warehouseId};
        List<StockBalanceResponse> balances = jdbc.query("""
            SELECT b.warehouse_id,b.product_id,p.sku,p.name,b.on_hand_base,u.code,p.min_alert_qty,b.version
            FROM stock_balances b JOIN products p ON p.id=b.product_id JOIN units u ON u.id=p.base_unit_id
            """ + where + " ORDER BY b.warehouse_id", (rs,row) -> new StockBalanceResponse(s(rs.getLong(1)),
            s(rs.getLong(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getString(6),
            rs.getBigDecimal(7),rs.getLong(8)), args);
        ProductResponse product = product(productId);
        BigDecimal total = balances.stream().map(StockBalanceResponse::onHandBase).reduce(BigDecimal.ZERO,BigDecimal::add);
        return new ProductStockDetail(product.id(),product.sku(),product.name(),product.baseUnit().code(),balances,total);
    }

    public Page<StockMovementResponse> movements(Long warehouseId, Long productId, Pageable pageable) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        java.util.ArrayList<Object> filters = new java.util.ArrayList<>();
        if (warehouseId != null) { where.append(" AND m.warehouse_id=?"); filters.add(warehouseId); }
        if (productId != null) { where.append(" AND m.product_id=?"); filters.add(productId); }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM stock_movements m" + where, Long.class, filters.toArray());
        String sql = """
            SELECT m.id,m.warehouse_id,m.product_id,p.name,m.quantity_delta_base,m.movement_type,
            m.source_type,m.source_line_id,u.username,m.occurred_at FROM stock_movements m
            JOIN products p ON p.id=m.product_id JOIN users u ON u.id=m.actor_user_id
            """ + where + " ORDER BY m.occurred_at DESC,m.id DESC LIMIT ? OFFSET ?";
        filters.add(pageable.getPageSize()); filters.add(pageable.getOffset());
        List<StockMovementResponse> content = jdbc.query(sql, (rs,row) -> new StockMovementResponse(
            s(rs.getLong(1)),s(rs.getLong(2)),s(rs.getLong(3)),rs.getString(4),rs.getBigDecimal(5),
            rs.getString(6),rs.getString(7),s(rs.getLong(8)),rs.getString(9),instant(rs.getObject(10))), filters.toArray());
        return new PageImpl<>(content,pageable,total);
    }

    public ExistingOperation existingCorrection(String key) {
        return existing("SELECT id,request_hash FROM stock_corrections WHERE idempotency_key=?", key);
    }

    public long insertCorrection(String code, long warehouseId, long productId, BigDecimal delta,
                                 String reason, long actorId, Instant at, String key, String hash) {
        return insert("""
            INSERT INTO stock_corrections(correction_code,warehouse_id,product_id,quantity_delta_base,
            reason,performed_by,occurred_at,idempotency_key,request_hash) VALUES(?,?,?,?,?,?,?,?,?)
            """, code, warehouseId, productId, delta, reason, actorId, Timestamp.from(at), key, hash);
    }

    public StockEntryResponse entry(long id) {
        Map<String,Object> h = jdbc.queryForMap("""
            SELECT e.id,e.label_code,e.warehouse_id,e.status,u.username,e.entry_at,e.note
            FROM stock_entries e JOIN users u ON u.id=e.entered_by WHERE e.id=?
            """, id);
        List<StockEntryLineResponse> lines = jdbc.query("""
            SELECT l.id,l.product_id,p.name,l.quantity,u.code,l.factor_snapshot,l.quantity_base,l.unit_cost
            FROM stock_entry_lines l JOIN products p ON p.id=l.product_id JOIN units u ON u.id=l.unit_id
            WHERE l.entry_id=? ORDER BY l.id
            """, (rs,row) -> new StockEntryLineResponse(s(rs.getLong(1)),s(rs.getLong(2)),rs.getString(3),
            rs.getBigDecimal(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getBigDecimal(8)), id);
        return new StockEntryResponse(s((Long)h.get("id")), (String)h.get("label_code"), s((Long)h.get("warehouse_id")),
            (String)h.get("status"), (String)h.get("username"), instant(h.get("entry_at")), (String)h.get("note"), lines);
    }

    public Page<StockEntryResponse> entries(Long warehouseId, Pageable pageable) {
        String where = warehouseId == null ? "" : " WHERE warehouse_id=?";
        Object[] countArgs = warehouseId == null ? new Object[]{} : new Object[]{warehouseId};
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM stock_entries" + where, Long.class, countArgs);
        String sql = "SELECT id FROM stock_entries" + where + " ORDER BY entry_at DESC,id DESC LIMIT ? OFFSET ?";
        Object[] args = warehouseId == null ? new Object[]{pageable.getPageSize(),pageable.getOffset()}
            : new Object[]{warehouseId,pageable.getPageSize(),pageable.getOffset()};
        List<Long> ids = jdbc.query(sql, (rs,row) -> rs.getLong(1), args);
        return new PageImpl<>(ids.stream().map(this::entry).toList(), pageable, total);
    }

    public StockExitResponse exit(long id) {
        Map<String,Object> h = jdbc.queryForMap("""
            SELECT e.id,e.exit_code,e.warehouse_id,e.status,cu.username created_by,vu.username validated_by,
            e.created_at,e.exit_at,e.reason,e.note FROM stock_exits e JOIN users cu ON cu.id=e.created_by
            LEFT JOIN users vu ON vu.id=e.validated_by WHERE e.id=?
            """, id);
        List<StockExitLineResponse> lines = jdbc.query("""
            SELECT l.id,l.product_id,p.name,l.quantity,u.code,l.factor_snapshot,l.quantity_base
            FROM stock_exit_lines l JOIN products p ON p.id=l.product_id JOIN units u ON u.id=l.unit_id
            WHERE l.exit_id=? ORDER BY l.id
            """, (rs,row) -> new StockExitLineResponse(s(rs.getLong(1)),s(rs.getLong(2)),rs.getString(3),
            rs.getBigDecimal(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7)), id);
        return new StockExitResponse(s((Long)h.get("id")),(String)h.get("exit_code"),s((Long)h.get("warehouse_id")),
            (String)h.get("status"),(String)h.get("created_by"),(String)h.get("validated_by"),
            instant(h.get("created_at")),instant(h.get("exit_at")),(String)h.get("reason"),(String)h.get("note"),lines);
    }

    public Page<StockExitResponse> exits(Long warehouseId, String status, Pageable pageable) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        java.util.ArrayList<Object> filters = new java.util.ArrayList<>();
        if (warehouseId != null) { where.append(" AND warehouse_id=?"); filters.add(warehouseId); }
        if (status != null && !status.isBlank()) { where.append(" AND status=?"); filters.add(status.toUpperCase(java.util.Locale.ROOT)); }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM stock_exits" + where, Long.class, filters.toArray());
        String sql = "SELECT id FROM stock_exits" + where + " ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?";
        filters.add(pageable.getPageSize()); filters.add(pageable.getOffset());
        List<Long> ids = jdbc.query(sql, (rs,row) -> rs.getLong(1), filters.toArray());
        return new PageImpl<>(ids.stream().map(this::exit).toList(), pageable, total);
    }

    public StockCorrectionResponse correction(long id) {
        return jdbc.queryForObject("""
            SELECT c.id,c.correction_code,c.warehouse_id,c.product_id,c.quantity_delta_base,c.reason,
            u.username,c.occurred_at FROM stock_corrections c JOIN users u ON u.id=c.performed_by WHERE c.id=?
            """, (rs,row) -> new StockCorrectionResponse(s(rs.getLong(1)),rs.getString(2),s(rs.getLong(3)),
            s(rs.getLong(4)),rs.getBigDecimal(5),rs.getString(6),rs.getString(7),instant(rs.getObject(8))), id);
    }

    private ExistingOperation existing(String sql, String key) {
        try { return jdbc.queryForObject(sql, (rs,row) -> new ExistingOperation(rs.getLong(1),rs.getString(2)), key); }
        catch (EmptyResultDataAccessException exception) { return null; }
    }

    private CategoryResponse category(long id) {
        return jdbc.queryForObject("SELECT id,code,name,active FROM product_categories WHERE id=?",
            (rs,row) -> new CategoryResponse(s(rs.getLong(1)),rs.getString(2),rs.getString(3),rs.getBoolean(4)), id);
    }
    private UnitResponse unit(long id) {
        return jdbc.queryForObject("SELECT id,code,label,dimension FROM units WHERE id=?",
            (rs,row) -> new UnitResponse(s(rs.getLong(1)),rs.getString(2),rs.getString(3),rs.getString(4)), id);
    }
    private ProductResponse product(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ProductResponse(s(rs.getLong("product_id")),rs.getString("sku"),rs.getString("product_name"),
            new CategoryResponse(s(rs.getLong("category_id")),rs.getString("category_code"),rs.getString("category_name"),rs.getBoolean("category_active")),
            new UnitResponse(s(rs.getLong("unit_id")),rs.getString("unit_code"),rs.getString("unit_label"),rs.getString("dimension")),
            rs.getBigDecimal("min_alert_qty"),rs.getBoolean("product_active"));
    }
    private String productSelect() { return """
        SELECT p.id product_id,p.sku,p.name product_name,p.min_alert_qty,p.active product_active,
        c.id category_id,c.code category_code,c.name category_name,c.active category_active,
        u.id unit_id,u.code unit_code,u.label unit_label,u.dimension
        FROM products p JOIN product_categories c ON c.id=p.category_id JOIN units u ON u.id=p.base_unit_id
        """; }
    private long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }
    private long insert(String sql, Object... values) {
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i=0;i<values.length;i++) ps.setObject(i+1, values[i]);
            return ps;
        }, key);
        if (key.getKey() == null) throw new IllegalStateException("Identifiant SQL non généré");
        return key.getKey().longValue();
    }
    private static String upper(String value) { return value.trim().toUpperCase(java.util.Locale.ROOT); }
    private static long id(String value) { try { return Long.parseLong(value); } catch (NumberFormatException e) { throw new IllegalArgumentException("Identifiant invalide"); } }
    private static String s(long value) { return Long.toString(value); }
    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof LocalDateTime local) return local.toInstant(ZoneOffset.UTC);
        throw new IllegalArgumentException("Date SQL inattendue");
    }

    public record ProductUnit(long productId,String productName,String categoryCode,long baseUnitId,long unitId,String unitCode,BigDecimal factor) {}
    public record ExistingOperation(long id,String requestHash) {}
    public record IdempotencyClaim(String requestHash,Long resourceId) {}
    public record ExitHeader(long id,long warehouseId,String status) {}
    public record ExitLine(long id,long productId,BigDecimal quantityBase) {}
}
