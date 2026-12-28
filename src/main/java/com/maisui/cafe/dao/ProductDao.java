package com.maisui.cafe.dao;

import com.maisui.cafe.db.DataException;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.model.Product;
import com.maisui.cafe.util.DateTimes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 商品与库存的数据访问。 */
public class ProductDao {

    private static final String SELECT_BASE = """
            SELECT p.id, p.category_id, c.name AS category_name, p.name, p.price_cents, p.stock, p.active
            FROM product p
            JOIN category c ON c.id = p.category_id
            """;

    private final Database db = Database.getInstance();

    public List<Product> list(Integer categoryId, String keyword, boolean includeInactive) {
        StringBuilder sql = new StringBuilder(SELECT_BASE).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (!includeInactive) {
            sql.append(" AND p.active = 1");
        }
        if (categoryId != null && categoryId > 0) {
            sql.append(" AND p.category_id = ?");
            params.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND p.name LIKE ?");
            params.add("%" + keyword.trim() + "%");
        }
        sql.append(" ORDER BY p.active DESC, c.sort_no, p.id");

        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<Product> products = new ArrayList<>();
                while (rs.next()) {
                    products.add(map(rs));
                }
                return products;
            }
        } catch (SQLException e) {
            throw new DataException("读取商品列表失败", e);
        }
    }

    public Optional<Product> findById(int id) {
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(SELECT_BASE + " WHERE p.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataException("读取商品失败", e);
        }
    }

    /** 新增商品并写入一条 INIT 库存流水。 */
    public int create(String name, int categoryId, int priceCents, int stock) {
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO product(category_id, name, price_cents, stock, active, created_at)
                        VALUES(?,?,?,?,1,?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, categoryId);
                    ps.setString(2, name);
                    ps.setInt(3, priceCents);
                    ps.setInt(4, stock);
                    ps.setString(5, DateTimes.now());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        id = keys.getInt(1);
                    }
                }
                logStock(connection, id, stock, "INIT", "新建商品初始库存");
                connection.commit();
                return id;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataException("新增商品失败", e);
        }
    }

    public void update(int id, String name, int categoryId, int priceCents) {
        String sql = "UPDATE product SET name = ?, category_id = ?, price_cents = ? WHERE id = ?";
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, categoryId);
            ps.setInt(3, priceCents);
            ps.setInt(4, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataException("修改商品失败", e);
        }
    }

    public void setActive(int id, boolean active) {
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement("UPDATE product SET active = ? WHERE id = ?")) {
            ps.setInt(1, active ? 1 : 0);
            ps.setInt(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataException("更新商品状态失败", e);
        }
    }

    public boolean hasOrderItems(int productId) {
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT COUNT(*) FROM order_item WHERE product_id = ?")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataException("检查商品销售记录失败", e);
        }
    }

    /** 删除商品：先清理库存流水，历史订单中的商品名快照不受影响。 */
    public void delete(int id) {
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement logs = connection.prepareStatement("DELETE FROM stock_log WHERE product_id = ?");
                 PreparedStatement product = connection.prepareStatement("DELETE FROM product WHERE id = ?")) {
                logs.setInt(1, id);
                logs.executeUpdate();
                product.setInt(1, id);
                product.executeUpdate();
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataException("删除商品失败，可能仍被订单引用", e);
        }
    }

    /** 补货：增加库存并写入流水。 */
    public void restock(int id, int qty, String note) {
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                increaseStock(connection, id, qty);
                logStock(connection, id, qty, "RESTOCK", note);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataException("补货失败", e);
        }
    }

    public int countLowStock(int threshold) {
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT COUNT(*) FROM product WHERE active = 1 AND stock <= ?")) {
            ps.setInt(1, threshold);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new DataException("统计库存预警失败", e);
        }
    }

    // ---------- 以下方法供结账/退款事务复用 ----------

    public StockRow stockRow(Connection connection, int productId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, name, price_cents, stock, active FROM product WHERE id = ?")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new StockRow(rs.getInt("id"), rs.getString("name"), rs.getInt("price_cents"),
                        rs.getInt("stock"), rs.getInt("active") == 1);
            }
        }
    }

    public void decreaseStock(Connection connection, int productId, int qty) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE product SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
            ps.setInt(1, qty);
            ps.setInt(2, productId);
            ps.setInt(3, qty);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("库存扣减失败，商品可能已售罄");
            }
        }
    }

    public void increaseStock(Connection connection, int productId, int qty) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE product SET stock = stock + ? WHERE id = ?")) {
            ps.setInt(1, qty);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    public void logStock(Connection connection, int productId, int delta, String type, String note)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO stock_log(product_id, change_qty, type, note, created_at) VALUES(?,?,?,?,?)")) {
            ps.setInt(1, productId);
            ps.setInt(2, delta);
            ps.setString(3, type);
            ps.setString(4, note);
            ps.setString(5, DateTimes.now());
            ps.executeUpdate();
        }
    }

    private Product map(ResultSet rs) throws SQLException {
        return new Product(rs.getInt("id"), rs.getInt("category_id"), rs.getString("category_name"),
                rs.getString("name"), rs.getInt("price_cents"), rs.getInt("stock"), rs.getInt("active") == 1);
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    public record StockRow(int id, String name, int priceCents, int stock, boolean active) {
    }
}
