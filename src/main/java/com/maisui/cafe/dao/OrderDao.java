package com.maisui.cafe.dao;

import com.maisui.cafe.db.DataException;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.model.OrderItem;
import com.maisui.cafe.util.DateTimes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 订单主表与明细的查询、写入。 */
public class OrderDao {

    private static final String SELECT_ORDER = """
            SELECT o.id, o.order_no, o.created_at, o.total_cents, o.discount_cents, o.paid_cents,
                   o.pay_method, o.status,
                   COALESCE((SELECT SUM(i.qty) FROM order_item i WHERE i.order_id = o.id), 0) AS item_count
            FROM orders o
            """;

    private final Database db = Database.getInstance();

    public List<Order> list(LocalDate from, LocalDate to, String keyword) {
        StringBuilder sql = new StringBuilder(SELECT_ORDER).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (from != null) {
            sql.append(" AND date(o.created_at) >= ?");
            params.add(DateTimes.DAY.format(from));
        }
        if (to != null) {
            sql.append(" AND date(o.created_at) <= ?");
            params.add(DateTimes.DAY.format(to));
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND o.order_no LIKE ?");
            params.add("%" + keyword.trim() + "%");
        }
        sql.append(" ORDER BY o.created_at DESC, o.id DESC");

        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Order> orders = new ArrayList<>();
                while (rs.next()) {
                    orders.add(map(rs));
                }
                return orders;
            }
        } catch (SQLException e) {
            throw new DataException("读取订单列表失败", e);
        }
    }

    public List<OrderItem> items(int orderId) {
        try (Connection connection = db.open()) {
            return items(connection, orderId);
        } catch (SQLException e) {
            throw new DataException("读取订单明细失败", e);
        }
    }

    public List<OrderItem> items(Connection connection, int orderId) throws SQLException {
        String sql = """
                SELECT id, product_id, product_name, unit_price_cents, qty, subtotal_cents
                FROM order_item WHERE order_id = ? ORDER BY id
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                List<OrderItem> items = new ArrayList<>();
                while (rs.next()) {
                    items.add(new OrderItem(rs.getInt("id"), rs.getInt("product_id"), rs.getString("product_name"),
                            rs.getInt("unit_price_cents"), rs.getInt("qty"), rs.getInt("subtotal_cents")));
                }
                return items;
            }
        }
    }

    public Optional<Order> findById(int id) {
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(SELECT_ORDER + " WHERE o.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataException("读取订单失败", e);
        }
    }

    public int insertOrder(Connection connection, String orderNo, LocalDateTime createdAt,
                           int totalCents, int discountCents, int paidCents, String payMethod) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO orders(order_no, created_at, total_cents, discount_cents, paid_cents, pay_method, status)
                VALUES(?,?,?,?,?,?, 'PAID')
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, orderNo);
            ps.setString(2, DateTimes.TS.format(createdAt));
            ps.setInt(3, totalCents);
            ps.setInt(4, discountCents);
            ps.setInt(5, paidCents);
            ps.setString(6, payMethod);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public void insertItem(Connection connection, int orderId, int productId, String productName,
                           int unitPriceCents, int qty) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO order_item(order_id, product_id, product_name, unit_price_cents, qty, subtotal_cents)
                VALUES(?,?,?,?,?,?)
                """)) {
            ps.setInt(1, orderId);
            ps.setInt(2, productId);
            ps.setString(3, productName);
            ps.setInt(4, unitPriceCents);
            ps.setInt(5, qty);
            ps.setInt(6, unitPriceCents * qty);
            ps.executeUpdate();
        }
    }

    public RefundRow refundRow(Connection connection, int orderId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT order_no, status FROM orders WHERE id = ?")) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new RefundRow(rs.getString("order_no"), rs.getString("status")) : null;
            }
        }
    }

    public void markRefunded(Connection connection, int orderId, LocalDateTime at) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE orders SET status = 'REFUNDED', refunded_at = ? WHERE id = ? AND status = 'PAID'")) {
            ps.setString(1, DateTimes.TS.format(at));
            ps.setInt(2, orderId);
            ps.executeUpdate();
        }
    }

    private Order map(ResultSet rs) throws SQLException {
        return new Order(rs.getInt("id"), rs.getString("order_no"),
                DateTimes.parse(rs.getString("created_at")), rs.getInt("total_cents"),
                rs.getInt("discount_cents"), rs.getInt("paid_cents"), rs.getString("pay_method"),
                rs.getString("status"), rs.getInt("item_count"));
    }

    public record RefundRow(String orderNo, String status) {
    }
}
