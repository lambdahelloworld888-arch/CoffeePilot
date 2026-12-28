package com.maisui.cafe.dao;

import com.maisui.cafe.db.DataException;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.model.DailySales;
import com.maisui.cafe.model.ProductSales;
import com.maisui.cafe.util.DateTimes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 经营统计查询（只统计未退款订单）。 */
public class StatsDao {

    private final Database db = Database.getInstance();

    /** 按天汇总营业额，并把没有订单的日期补 0，保证图表连续。 */
    public List<DailySales> dailySales(LocalDate from, LocalDate to) {
        String sql = """
                SELECT date(created_at) AS day, SUM(paid_cents) AS revenue, COUNT(*) AS order_count
                FROM orders
                WHERE status = 'PAID' AND date(created_at) BETWEEN ? AND ?
                GROUP BY day
                ORDER BY day
                """;
        Map<LocalDate, DailySales> found = new HashMap<>();
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, DateTimes.DAY.format(from));
            ps.setString(2, DateTimes.DAY.format(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate day = LocalDate.parse(rs.getString("day"));
                    found.put(day, new DailySales(day, rs.getLong("revenue"), rs.getInt("order_count")));
                }
            }
        } catch (SQLException e) {
            throw new DataException("统计每日营业额失败", e);
        }

        List<DailySales> result = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            result.add(found.getOrDefault(day, new DailySales(day, 0, 0)));
        }
        return result;
    }

    public List<ProductSales> topProducts(LocalDate from, LocalDate to, int limit) {
        String sql = """
                SELECT i.product_name AS name, SUM(i.qty) AS qty, SUM(i.subtotal_cents) AS revenue
                FROM order_item i
                JOIN orders o ON o.id = i.order_id
                WHERE o.status = 'PAID' AND date(o.created_at) BETWEEN ? AND ?
                GROUP BY i.product_name
                ORDER BY qty DESC, revenue DESC
                LIMIT ?
                """;
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, DateTimes.DAY.format(from));
            ps.setString(2, DateTimes.DAY.format(to));
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<ProductSales> products = new ArrayList<>();
                while (rs.next()) {
                    products.add(new ProductSales(rs.getString("name"), rs.getInt("qty"), rs.getLong("revenue")));
                }
                return products;
            }
        } catch (SQLException e) {
            throw new DataException("统计热销商品失败", e);
        }
    }
}
