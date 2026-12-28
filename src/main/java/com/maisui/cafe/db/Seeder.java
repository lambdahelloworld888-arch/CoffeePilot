package com.maisui.cafe.db;

import com.maisui.cafe.util.DateTimes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 仅在数据库为空时写入演示数据：
 * 1) 4 个分类、15 个商品与初始库存；
 * 2) 最近 7 天的示例订单，方便第一次运行就能看到统计图表。
 * 演示订单属于“历史记录”，不会扣减当前库存。
 */
final class Seeder {

    private final Database db = Database.getInstance();

    void seedIfEmpty() {
        try (Connection connection = db.open()) {
            if (count(connection, "category") > 0) {
                return;
            }
            connection.setAutoCommit(false);
            try {
                List<SeedProduct> products = seedCatalog(connection);
                seedOrders(connection, products);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataException("写入演示数据失败", e);
        }
    }

    private List<SeedProduct> seedCatalog(Connection connection) throws SQLException {
        Map<String, Integer> categories = new LinkedHashMap<>();
        categories.put("咖啡", insertCategory(connection, "咖啡", 1));
        categories.put("茶饮", insertCategory(connection, "茶饮", 2));
        categories.put("甜点", insertCategory(connection, "甜点", 3));
        categories.put("轻食", insertCategory(connection, "轻食", 4));

        String[][] catalog = {
                {"咖啡", "美式", "1500", "80"},
                {"咖啡", "拿铁", "2200", "80"},
                {"咖啡", "卡布奇诺", "2200", "60"},
                {"咖啡", "生椰拿铁", "2600", "60"},
                {"咖啡", "燕麦拿铁", "2500", "50"},
                {"茶饮", "柠檬红茶", "1600", "50"},
                {"茶饮", "茉莉花茶", "1400", "50"},
                {"茶饮", "杨枝甘露", "2400", "40"},
                {"甜点", "提拉米苏", "2800", "24"},
                {"甜点", "巴斯克芝士", "2600", "20"},
                {"甜点", "可颂", "1200", "30"},
                {"甜点", "肉桂卷", "1800", "18"},
                {"轻食", "火腿三明治", "2200", "20"},
                {"轻食", "鸡胸沙拉", "2600", "16"},
                {"轻食", "原味贝果", "1500", "22"}
        };

        List<SeedProduct> products = new ArrayList<>();
        for (String[] row : catalog) {
            int id = insertProduct(connection,
                    categories.get(row[0]), row[1], Integer.parseInt(row[2]), Integer.parseInt(row[3]));
            products.add(new SeedProduct(id, row[1], Integer.parseInt(row[2])));
        }
        return products;
    }

    private int insertCategory(Connection connection, String name, int sortNo) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO category(name, sort_no) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setInt(2, sortNo);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private int insertProduct(Connection connection, int categoryId, String name, int priceCents, int stock)
            throws SQLException {
        int id;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO product(category_id, name, price_cents, stock, active, created_at) VALUES(?,?,?,?,1,?)",
                Statement.RETURN_GENERATED_KEYS)) {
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
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO stock_log(product_id, change_qty, type, note, created_at) VALUES(?,?,?,?,?)")) {
            ps.setInt(1, id);
            ps.setInt(2, stock);
            ps.setString(3, "INIT");
            ps.setString(4, "开业初始库存");
            ps.setString(5, DateTimes.now());
            ps.executeUpdate();
        }
        return id;
    }

    private void seedOrders(Connection connection, List<SeedProduct> products) throws SQLException {
        Random random = new Random(20261228L);
        String[] payMethods = {"微信", "支付宝", "现金", "银行卡"};
        LocalDate today = LocalDate.now();
        int sequence = 1;

        for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
            LocalDate day = today.minusDays(daysAgo);
            int orderCount = 3 + random.nextInt(4);
            for (int index = 0; index < orderCount; index++) {
                LocalDateTime time = day.atTime(9 + random.nextInt(11), random.nextInt(60), random.nextInt(60));
                int itemKinds = 1 + random.nextInt(3);
                Map<SeedProduct, Integer> picked = new LinkedHashMap<>();
                for (int i = 0; i < itemKinds; i++) {
                    SeedProduct product = products.get(random.nextInt(products.size()));
                    picked.merge(product, 1 + random.nextInt(2), Integer::sum);
                }
                int total = picked.entrySet().stream()
                        .mapToInt(e -> e.getKey().priceCents() * e.getValue()).sum();
                boolean member = random.nextInt(10) < 3;
                int paid = member ? (int) ((total * 9L + 5) / 10) : total;
                boolean refunded = daysAgo == 2 && index == 0;
                String orderNo = "S" + DateTimes.COMPACT.format(day) + String.format("%03d", sequence++);

                int orderId;
                try (PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO orders(order_no, created_at, total_cents, discount_cents, paid_cents,
                                           pay_method, status, refunded_at)
                        VALUES(?,?,?,?,?,?,?,?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, orderNo);
                    ps.setString(2, DateTimes.TS.format(time));
                    ps.setInt(3, total);
                    ps.setInt(4, total - paid);
                    ps.setInt(5, paid);
                    ps.setString(6, payMethods[random.nextInt(payMethods.length)]);
                    ps.setString(7, refunded ? "REFUNDED" : "PAID");
                    ps.setString(8, refunded ? DateTimes.TS.format(time.plusMinutes(20)) : null);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        orderId = keys.getInt(1);
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO order_item(order_id, product_id, product_name, unit_price_cents, qty, subtotal_cents)
                        VALUES(?,?,?,?,?,?)
                        """)) {
                    for (Map.Entry<SeedProduct, Integer> entry : picked.entrySet()) {
                        SeedProduct product = entry.getKey();
                        int qty = entry.getValue();
                        ps.setInt(1, orderId);
                        ps.setInt(2, product.id());
                        ps.setString(3, product.name());
                        ps.setInt(4, product.priceCents());
                        ps.setInt(5, qty);
                        ps.setInt(6, product.priceCents() * qty);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
        }
    }

    private int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private record SeedProduct(int id, String name, int priceCents) {
    }
}
