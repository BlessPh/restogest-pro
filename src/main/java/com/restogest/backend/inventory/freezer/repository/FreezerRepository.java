package com.restogest.backend.inventory.freezer.repository;

import static com.restogest.backend.inventory.freezer.dto.FreezerDtos.*;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class FreezerRepository {
    private final JdbcTemplate jdbc;
    public FreezerRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public Page<FreezerResponse> freezers(Long salesPointId,Pageable pageable) {
        String where=salesPointId==null?"":" WHERE f.sales_point_id=?";
        Object[] filter=salesPointId==null?new Object[]{}:new Object[]{salesPointId};
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM freezers f"+where,Long.class,filter);
        String sql=freezerSelect()+where+" ORDER BY f.allocation_priority,f.id LIMIT ? OFFSET ?";
        Object[] args=salesPointId==null?new Object[]{pageable.getPageSize(),pageable.getOffset()}
            :new Object[]{salesPointId,pageable.getPageSize(),pageable.getOffset()};
        return new PageImpl<>(jdbc.query(sql,(rs,row)->freezer(rs),args),pageable,total);
    }

    public FreezerResponse freezer(long id) {
        try { return jdbc.queryForObject(freezerSelect()+" WHERE f.id=?",(rs,row)->freezer(rs),id); }
        catch (EmptyResultDataAccessException e) { return null; }
    }

    public long createFreezer(FreezerRequest request) {
        return insert("INSERT INTO freezers(sales_point_id,code,name,allocation_priority,active) VALUES(?,?,?,?,?)",
            id(request.salesPointId()),upper(request.code()),request.name().trim(),request.allocationPriority(),
            request.active()==null||request.active());
    }

    public void updateFreezer(long id,FreezerRequest request) {
        jdbc.update("UPDATE freezers SET sales_point_id=?,code=?,name=?,allocation_priority=?,active=? WHERE id=?",
            id(request.salesPointId()),upper(request.code()),request.name().trim(),request.allocationPriority(),
            request.active()==null||request.active(),id);
    }

    public boolean salesPointExists(long id) {
        Integer value=jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM sales_points WHERE id=? AND active=TRUE)",Integer.class,id);
        return value!=null&&value==1;
    }

    public boolean assignedToSalesPoint(String username,long salesPointId) {
        Integer value=jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM users u JOIN user_assignments a ON a.user_id=u.id
            WHERE u.username=? AND a.target_type='SALES_POINT' AND a.target_id=?)
            """,Integer.class,username,salesPointId);
        return value!=null&&value==1;
    }

    public ExitForReplenishment exitByCode(String code) {
        try { return jdbc.queryForObject("SELECT id,exit_code,status FROM stock_exits WHERE exit_code=? FOR UPDATE",
            (rs,row)->new ExitForReplenishment(rs.getLong(1),rs.getString(2),rs.getString(3)),upper(code)); }
        catch (EmptyResultDataAccessException e) { return null; }
    }

    public List<ReplenishableLine> replenishableLines(long exitId) {
        return jdbc.query("""
            SELECT l.id,l.product_id,p.name,l.quantity_base,pc.code,u.code
            FROM stock_exit_lines l JOIN products p ON p.id=l.product_id
            JOIN product_categories pc ON pc.id=p.category_id JOIN units u ON u.id=p.base_unit_id
            WHERE l.exit_id=? ORDER BY l.id
            """,(rs,row)->new ReplenishableLine(rs.getLong(1),rs.getLong(2),rs.getString(3),rs.getBigDecimal(4),
            rs.getString(5),rs.getString(6)),exitId);
    }

    public long insertReplenishment(String code,long exitId,long freezerId,long actorId,Instant at,String key,String hash) {
        return insert("""
            INSERT INTO freezer_replenishments(replenishment_code,stock_exit_id,freezer_id,confirmed_by,
            confirmed_at,idempotency_key,request_hash) VALUES(?,?,?,?,?,?,?)
            """,code,exitId,freezerId,actorId,Timestamp.from(at),key,hash);
    }

    public long insertReplenishmentLine(long headerId,long exitLineId,long productId,BigDecimal bottles) {
        return insert("""
            INSERT INTO freezer_replenishment_lines(replenishment_id,stock_exit_line_id,product_id,bottle_quantity)
            VALUES(?,?,?,?)
            """,headerId,exitLineId,productId,bottles);
    }

    public ReplenishmentResponse replenishment(long id) {
        Map<String,Object> h=jdbc.queryForMap("""
            SELECT r.id,r.replenishment_code,r.stock_exit_id,e.exit_code,r.freezer_id,u.username,r.confirmed_at
            FROM freezer_replenishments r JOIN stock_exits e ON e.id=r.stock_exit_id
            JOIN users u ON u.id=r.confirmed_by WHERE r.id=?
            """,id);
        FreezerResponse freezer=freezer((Long)h.get("freezer_id"));
        List<ReplenishmentLineResponse> lines=jdbc.query("""
            SELECT l.id,l.stock_exit_line_id,l.product_id,p.name,l.bottle_quantity
            FROM freezer_replenishment_lines l JOIN products p ON p.id=l.product_id
            WHERE l.replenishment_id=? ORDER BY l.id
            """,(rs,row)->new ReplenishmentLineResponse(s(rs.getLong(1)),s(rs.getLong(2)),s(rs.getLong(3)),
            rs.getString(4),rs.getBigDecimal(5)),id);
        return new ReplenishmentResponse(s((Long)h.get("id")),(String)h.get("replenishment_code"),
            s((Long)h.get("stock_exit_id")),(String)h.get("exit_code"),freezer,(String)h.get("username"),
            instant(h.get("confirmed_at")),lines);
    }

    public Page<ReplenishmentResponse> replenishments(Long freezerId,Pageable pageable) {
        String where=freezerId==null?"":" WHERE freezer_id=?";
        Object[] filter=freezerId==null?new Object[]{}:new Object[]{freezerId};
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM freezer_replenishments"+where,Long.class,filter);
        String sql="SELECT id FROM freezer_replenishments"+where+" ORDER BY confirmed_at DESC,id DESC LIMIT ? OFFSET ?";
        Object[] args=freezerId==null?new Object[]{pageable.getPageSize(),pageable.getOffset()}
            :new Object[]{freezerId,pageable.getPageSize(),pageable.getOffset()};
        List<Long> ids=jdbc.query(sql,(rs,row)->rs.getLong(1),args);
        return new PageImpl<>(ids.stream().map(this::replenishment).toList(),pageable,total);
    }

    public void lockBalance(long freezerId,long productId) {
        jdbc.update("""
            INSERT IGNORE INTO freezer_stock_balances(freezer_id,product_id,on_hand_bottles,reserved_bottles,version)
            VALUES(?,?,0,0,0)
            """,freezerId,productId);
        jdbc.queryForObject("SELECT version FROM freezer_stock_balances WHERE freezer_id=? AND product_id=? FOR UPDATE",
            Long.class,freezerId,productId);
    }

    public void updateBalance(long freezerId,long productId,BigDecimal onHandDelta,BigDecimal reservedDelta) {
        jdbc.update("""
            UPDATE freezer_stock_balances SET on_hand_bottles=on_hand_bottles+?,
            reserved_bottles=reserved_bottles+?,version=version+1 WHERE freezer_id=? AND product_id=?
            """,onHandDelta,reservedDelta,freezerId,productId);
    }

    public void movement(long freezerId,long productId,BigDecimal onHandDelta,BigDecimal reservedDelta,
                         String type,String sourceType,long sourceId,long actorId,Instant at) {
        jdbc.update("""
            INSERT INTO freezer_stock_movements(freezer_id,product_id,on_hand_delta_bottles,
            reserved_delta_bottles,movement_type,source_type,source_id,actor_user_id,occurred_at)
            VALUES(?,?,?,?,?,?,?,?,?)
            """,freezerId,productId,onHandDelta,reservedDelta,type,sourceType,sourceId,actorId,Timestamp.from(at));
    }

    public Page<FreezerStockResponse> stocks(Long salesPointId,Long freezerId,Pageable pageable) {
        StringBuilder where=new StringBuilder(" WHERE 1=1"); java.util.ArrayList<Object> filters=new java.util.ArrayList<>();
        if(salesPointId!=null){where.append(" AND f.sales_point_id=?");filters.add(salesPointId);}
        if(freezerId!=null){where.append(" AND b.freezer_id=?");filters.add(freezerId);}
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM freezer_stock_balances b JOIN freezers f ON f.id=b.freezer_id"+where,
            Long.class,filters.toArray());
        String sql="""
            SELECT b.freezer_id,f.code,f.sales_point_id,b.product_id,p.sku,p.name,b.on_hand_bottles,
            b.reserved_bottles,(b.on_hand_bottles-b.reserved_bottles),b.version
            FROM freezer_stock_balances b JOIN freezers f ON f.id=b.freezer_id JOIN products p ON p.id=b.product_id
            """+where+" ORDER BY f.allocation_priority,f.id,p.name LIMIT ? OFFSET ?";
        filters.add(pageable.getPageSize());filters.add(pageable.getOffset());
        List<FreezerStockResponse> content=jdbc.query(sql,(rs,row)->new FreezerStockResponse(s(rs.getLong(1)),
            rs.getString(2),s(rs.getLong(3)),s(rs.getLong(4)),rs.getString(5),rs.getString(6),rs.getBigDecimal(7),
            rs.getBigDecimal(8),rs.getBigDecimal(9),rs.getLong(10)),filters.toArray());
        return new PageImpl<>(content,pageable,total);
    }

    public Page<FreezerMovementResponse> movements(Long freezerId,Pageable pageable) {
        String where=freezerId==null?"":" WHERE m.freezer_id=?";
        Object[] filter=freezerId==null?new Object[]{}:new Object[]{freezerId};
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM freezer_stock_movements m"+where,Long.class,filter);
        String sql="""
            SELECT m.id,m.freezer_id,m.product_id,p.name,m.on_hand_delta_bottles,m.reserved_delta_bottles,
            m.movement_type,m.source_type,m.source_id,u.username,m.occurred_at FROM freezer_stock_movements m
            JOIN products p ON p.id=m.product_id JOIN users u ON u.id=m.actor_user_id
            """+where+" ORDER BY m.occurred_at DESC,m.id DESC LIMIT ? OFFSET ?";
        Object[] args=freezerId==null?new Object[]{pageable.getPageSize(),pageable.getOffset()}
            :new Object[]{freezerId,pageable.getPageSize(),pageable.getOffset()};
        return new PageImpl<>(jdbc.query(sql,(rs,row)->new FreezerMovementResponse(s(rs.getLong(1)),s(rs.getLong(2)),
            s(rs.getLong(3)),rs.getString(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getString(7),rs.getString(8),
            s(rs.getLong(9)),rs.getString(10),instant(rs.getObject(11))),args),pageable,total);
    }

    public List<AvailableFreezer> lockAvailable(long salesPointId,long productId) {
        return jdbc.query("""
            SELECT b.freezer_id,f.code,b.on_hand_bottles-b.reserved_bottles available
            FROM freezer_stock_balances b JOIN freezers f ON f.id=b.freezer_id
            WHERE f.sales_point_id=? AND f.active=TRUE AND b.product_id=?
            ORDER BY f.allocation_priority,f.id FOR UPDATE
            """,(rs,row)->new AvailableFreezer(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3)),salesPointId,productId);
    }

    public long insertReservation(long orderItemId,long salesPointId,long freezerId,long productId,
                                  BigDecimal quantity,long actorId,Instant at) {
        return insert("""
            INSERT INTO drink_stock_reservations(order_item_id,sales_point_id,freezer_id,product_id,
            quantity_bottles,status,created_by,created_at) VALUES(?,?,?,?,?,'RESERVED',?,?)
            """,orderItemId,salesPointId,freezerId,productId,quantity,actorId,Timestamp.from(at));
    }

    public List<ReservationRow> lockReservations(long orderItemId) {
        return jdbc.query("""
            SELECT r.id,r.order_item_id,r.sales_point_id,r.freezer_id,f.code,r.product_id,r.quantity_bottles,r.status
            FROM drink_stock_reservations r JOIN freezers f ON f.id=r.freezer_id
            WHERE r.order_item_id=? ORDER BY r.freezer_id FOR UPDATE
            """,(rs,row)->new ReservationRow(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getLong(4),rs.getString(5),
            rs.getLong(6),rs.getBigDecimal(7),rs.getString(8)),orderItemId);
    }

    public void reservationStatus(long id,String status,Instant at) {
        if("RELEASED".equals(status))
            jdbc.update("UPDATE drink_stock_reservations SET status='RELEASED',released_at=? WHERE id=?",Timestamp.from(at),id);
        else jdbc.update("UPDATE drink_stock_reservations SET status='CONSUMED',consumed_at=? WHERE id=?",Timestamp.from(at),id);
    }

    private String freezerSelect(){return """
        SELECT f.id,f.sales_point_id,s.name sales_point_name,f.code,f.name,f.allocation_priority,f.active
        FROM freezers f JOIN sales_points s ON s.id=f.sales_point_id
        """;}
    private FreezerResponse freezer(java.sql.ResultSet rs)throws java.sql.SQLException{return new FreezerResponse(
        s(rs.getLong(1)),s(rs.getLong(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getInt(6),rs.getBoolean(7));}
    private long insert(String sql,Object...values){var key=new GeneratedKeyHolder();jdbc.update(c->{PreparedStatement ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<values.length;i++)ps.setObject(i+1,values[i]);return ps;},key);if(key.getKey()==null)throw new IllegalStateException("Identifiant SQL non généré");return key.getKey().longValue();}
    private static String upper(String value){return value.trim().toUpperCase(java.util.Locale.ROOT);}
    private static long id(String value){try{return Long.parseLong(value);}catch(Exception e){throw new IllegalArgumentException("Identifiant invalide");}}
    private static String s(long value){return Long.toString(value);}
    private static Instant instant(Object value){if(value==null)return null;if(value instanceof Timestamp t)return t.toInstant();if(value instanceof LocalDateTime l)return l.toInstant(ZoneOffset.UTC);throw new IllegalArgumentException("Date SQL inattendue");}

    public record ExitForReplenishment(long id,String code,String status){}
    public record ReplenishableLine(long exitLineId,long productId,String productName,BigDecimal bottles,String categoryCode,String baseUnitCode){}
    public record AvailableFreezer(long freezerId,String freezerCode,BigDecimal available){}
    public record ReservationRow(long id,long orderItemId,long salesPointId,long freezerId,String freezerCode,long productId,BigDecimal quantity,String status){}
}
