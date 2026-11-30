package com.restogest.backend.reports.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportRepository {
    private final JdbcTemplate jdbc;

    public ReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> sales(Instant from, Instant to, Long salesPointId) {
        return jdbc.queryForList("""
            SELECT DATE(b.closed_at) AS business_date, rt.sales_point_id,
                   b.currency_code, COUNT(*) AS bill_count,
                   SUM(b.total_amount) AS sales_total
            FROM bills b
            JOIN table_sessions ts ON ts.id=b.table_session_id
            JOIN restaurant_tables rt ON rt.id=ts.table_id
            WHERE b.status='PAID'
              AND (? IS NULL OR b.closed_at>=?) AND (? IS NULL OR b.closed_at<?)
              AND (? IS NULL OR rt.sales_point_id=?)
            GROUP BY DATE(b.closed_at),rt.sales_point_id,b.currency_code
            ORDER BY business_date DESC,rt.sales_point_id,b.currency_code
            """, ts(from), ts(from), ts(to), ts(to), salesPointId, salesPointId);
    }

    public List<Map<String, Object>> employees(Instant from, Instant to, Long salesPointId) {
        return jdbc.queryForList("""
            SELECT u.id AS employee_id,u.username,u.first_name,u.last_name,
                   b.currency_code,COUNT(DISTINCT b.id) AS bill_count,
                   SUM(oi.line_total) AS sales_total
            FROM bills b
            JOIN users u ON u.id=b.responsible_server_id
            JOIN table_sessions ts ON ts.id=b.table_session_id
            JOIN restaurant_tables rt ON rt.id=ts.table_id
            JOIN orders o ON o.table_session_id=ts.id AND o.status='SUBMITTED'
            JOIN order_items oi ON oi.order_id=o.id AND oi.status<>'CANCELLED'
            WHERE b.status='PAID'
              AND (? IS NULL OR b.closed_at>=?) AND (? IS NULL OR b.closed_at<?)
              AND (? IS NULL OR rt.sales_point_id=?)
            GROUP BY u.id,u.username,u.first_name,u.last_name,b.currency_code
            ORDER BY sales_total DESC
            """, ts(from), ts(from), ts(to), ts(to), salesPointId, salesPointId);
    }

    public List<Map<String, Object>> stock(Long warehouseId) {
        return jdbc.queryForList("""
            SELECT sb.warehouse_id,w.name AS warehouse,p.id AS product_id,p.name AS product,
                   sb.on_hand_base AS on_hand,sb.version
            FROM stock_balances sb
            JOIN warehouses w ON w.id=sb.warehouse_id
            JOIN products p ON p.id=sb.product_id
            WHERE (? IS NULL OR sb.warehouse_id=?)
            ORDER BY w.name,p.name
            """, warehouseId, warehouseId);
    }

    public List<Map<String, Object>> stockMovements(Instant from, Instant to, Long warehouseId) {
        return jdbc.queryForList("""
            SELECT sm.id,sm.warehouse_id,p.name AS product,sm.movement_type,
                   sm.quantity_delta_base,sm.source_type,sm.source_line_id,
                   u.username AS performed_by,sm.occurred_at
            FROM stock_movements sm
            JOIN products p ON p.id=sm.product_id
            JOIN users u ON u.id=sm.actor_user_id
            WHERE (? IS NULL OR sm.occurred_at>=?) AND (? IS NULL OR sm.occurred_at<?)
              AND (? IS NULL OR sm.warehouse_id=?)
            ORDER BY sm.occurred_at DESC,sm.id DESC
            """, ts(from), ts(from), ts(to), ts(to), warehouseId, warehouseId);
    }

    public List<Map<String, Object>> cash(Instant from, Instant to, Long salesPointId) {
        return jdbc.queryForList("""
            SELECT cs.id AS cash_session_id,cr.code AS register_code,cr.sales_point_id,
                   cs.status,cs.opened_at,cs.closed_at,cm.currency_code,
                   SUM(CASE WHEN cm.type='IN' THEN cm.amount ELSE -cm.amount END) AS net_amount
            FROM cash_sessions cs
            JOIN cash_registers cr ON cr.id=cs.cash_register_id
            LEFT JOIN cash_movements cm ON cm.cash_session_id=cs.id
            WHERE (? IS NULL OR cs.opened_at>=?) AND (? IS NULL OR cs.opened_at<?)
              AND (? IS NULL OR cr.sales_point_id=?)
            GROUP BY cs.id,cr.code,cr.sales_point_id,cs.status,cs.opened_at,cs.closed_at,cm.currency_code
            ORDER BY cs.opened_at DESC,cs.id DESC,cm.currency_code
            """, ts(from), ts(from), ts(to), ts(to), salesPointId, salesPointId);
    }

    public List<Map<String, Object>> currencies(Instant from, Instant to) {
        return jdbc.queryForList("""
            SELECT er.id,er.from_currency,er.to_currency,er.rate,er.valid_from,er.valid_to,
                   u.username AS created_by
            FROM exchange_rates er JOIN users u ON u.id=er.created_by
            WHERE (? IS NULL OR er.valid_from>=?) AND (? IS NULL OR er.valid_from<?)
            ORDER BY er.valid_from DESC,er.id DESC
            """, ts(from), ts(from), ts(to), ts(to));
    }

    private Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
