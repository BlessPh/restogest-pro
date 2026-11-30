package com.restogest.backend.receipt.repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReceiptRepository {
    private final JdbcTemplate jdbc;

    public ReceiptRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ReceiptData receipt(long billId) {
        try {
            ReceiptHeader header = jdbc.queryForObject("""
                SELECT b.id,b.bill_number,b.status,b.currency_code,b.total_amount,b.paid_amount,
                       b.closed_at,sp.name,rt.number,
                       COALESCE((SELECT setting_value FROM app_settings WHERE setting_key='restaurantName'),'RESTOGEST PRO')
                FROM bills b
                JOIN table_sessions ts ON ts.id=b.table_session_id
                JOIN restaurant_tables rt ON rt.id=ts.table_id
                JOIN sales_points sp ON sp.id=rt.sales_point_id
                WHERE b.id=?
                """, (rs, row) -> new ReceiptHeader(
                    rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                    rs.getBigDecimal(5), rs.getBigDecimal(6), instant(rs.getObject(7)),
                    rs.getString(8), rs.getString(9), rs.getString(10)), billId);
            List<ReceiptLine> lines = jdbc.query("""
                SELECT mi.name,SUM(oi.quantity),SUM(oi.line_total)
                FROM bills b
                JOIN orders o ON o.table_session_id=b.table_session_id AND o.status='SUBMITTED'
                JOIN order_items oi ON oi.order_id=o.id AND oi.status<>'CANCELLED'
                JOIN menu_items mi ON mi.id=oi.menu_item_id
                WHERE b.id=? GROUP BY mi.id,mi.name ORDER BY MIN(oi.id)
                """, (rs, row) -> new ReceiptLine(rs.getString(1), rs.getBigDecimal(2), rs.getBigDecimal(3)), billId);
            List<ReceiptPayment> payments = jdbc.query("""
                SELECT amount,currency_code,method FROM bill_payments
                WHERE bill_id=? AND status='CONFIRMED' ORDER BY id
                """, (rs, row) -> new ReceiptPayment(rs.getBigDecimal(1), rs.getString(2), rs.getString(3)), billId);
            return new ReceiptData(header, lines, payments);
        } catch (EmptyResultDataAccessException exception) {
            return null;
        }
    }

    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof LocalDateTime dateTime) return dateTime.toInstant(ZoneOffset.UTC);
        throw new IllegalArgumentException("Date SQL inattendue");
    }

    public record ReceiptData(ReceiptHeader header, List<ReceiptLine> lines, List<ReceiptPayment> payments) {}
    public record ReceiptHeader(long id, String number, String status, String currency, BigDecimal total,
                                BigDecimal paid, Instant closedAt, String salesPoint, String tableNumber,
                                String restaurantName) {}
    public record ReceiptLine(String label, BigDecimal quantity, BigDecimal total) {}
    public record ReceiptPayment(BigDecimal amount, String currency, String method) {}
}
