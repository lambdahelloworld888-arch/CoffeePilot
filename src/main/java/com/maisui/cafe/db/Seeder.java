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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 仅在数据库为空时写入演示数据：
 * 1) 6 个分类、21 个商品（含季节限定与停售商品）；
 * 2) 最近 30 天的示例订单，周末订单更多，含 2 笔已退款订单；
 * 3) 所有订单都按真实流程写入库存流水并扣减库存，退款单写入退款流水并回滚库存，
 *    保证 product.stock = SUM(stock_log.change_qty)。
 */
final class Seeder {

    private static final int SEED_DAYS = 30;
    private static final long RANDOM_SEED = 20261230L;

    private final Database db = Database.getInstance();

    void seedIfEmpty() {
        try (Connection connection = db.open()) {
            if (count(connection, "category") > 0) {
                return;
            }
            connection.setAutoCommit(false);
            try {
                List<ProductDef> products = catalog();
                List<PlannedOrder> orders = planOrders(products);
                seedCatalog(connection, products, orders);
                seedOrders(connection, orders);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataException("写入演示数据失败", e);
        }
    }

    private List<ProductDef> catalog() {
        List<ProductDef> list = new ArrayList<>();
        // 咖啡
        list.add(new ProductDef("咖啡", "美式", 1500, 12, 42, true));
        list.add(new ProductDef("咖啡", "拿铁", 2200, 15, 38, true));
        list.add(new ProductDef("咖啡", "卡布奇诺", 2200, 7, 30, true));
        list.add(new ProductDef("咖啡", "生椰拿铁", 2600, 13, 2, true));
        list.add(new ProductDef("咖啡", "燕麦拿铁", 2500, 7, 26, true));
        list.add(new ProductDef("咖啡", "冷萃气泡美式", 1800, 0, 12, false));
        // 茶饮
        list.add(new ProductDef("茶饮", "柠檬红茶", 1600, 6, 34, true));
        list.add(new ProductDef("茶饮", "茉莉花茶", 1400, 4, 36, true));
        list.add(new ProductDef("茶饮", "杨枝甘露", 2400, 5, 24, true));
        // 甜点
        list.add(new ProductDef("甜点", "提拉米苏", 2800, 5, 4, true));
        list.add(new ProductDef("甜点", "巴斯克芝士", 2600, 4, 20, true));
        list.add(new ProductDef("甜点", "可颂", 1200, 6, 3, true));
        list.add(new ProductDef("甜点", "肉桂卷", 1800, 3, 18, true));
        // 轻食
        list.add(new ProductDef("轻食", "火腿三明治", 2200, 4, 22, true));
        list.add(new ProductDef("轻食", "鸡胸沙拉", 2600, 3, 16, true));
        list.add(new ProductDef("轻食", "原味贝果", 1500, 3, 28, true));
        // 季节限定
        list.add(new ProductDef("季节限定", "桂花拿铁", 2800, 5, 20, true));
        list.add(new ProductDef("季节限定", "草莓雪乳", 2700, 4, 18, true));
        list.add(new ProductDef("季节限定", "柚子美式", 1900, 0, 12, false));
        // 零售
        list.add(new ProductDef("零售", "挂耳咖啡礼盒", 3800, 1, 15, true));
        list.add(new ProductDef("零售", "随行保温杯", 8800, 1, 10, true));
        return list;
    }

    /** 先在内存中排好 30 天的订单，便于按销量反推每个商品的初始库存。 */
    private List<PlannedOrder> planOrders(List<ProductDef> products) {
        List<ProductDef> sellable = products.stream().filter(ProductDef::active).toList();
        int totalWeight = sellable.stream().mapToInt(ProductDef::weight).sum();
        Random random = new Random(RANDOM_SEED);
        String[] payMethods = {"微信", "微信", "微信", "微信", "支付宝", "支付宝", "支付宝", "现金", "银行卡"};
        LocalDate today = LocalDate.now();
        List<PlannedOrder> orders = new ArrayList<>();

        for (int daysAgo = SEED_DAYS - 1; daysAgo >= 0; daysAgo--) {
            LocalDate day = today.minusDays(daysAgo);
            boolean weekend = day.getDayOfWeek().getValue() >= 6;
            int orderCount = weekend ? 10 + random.nextInt(5) : 5 + random.nextInt(5);

            List<LocalDateTime> times = new ArrayList<>();
            for (int i = 0; i < orderCount; i++) {
                int hour = 8 + random.nextInt(13);
                times.add(day.atTime(hour, random.nextInt(60), random.nextInt(60)));
            }
            times.sort(LocalDateTime::compareTo);

            for (int index = 0; index < orderCount; index++) {
                LocalDateTime time = times.get(index);
                int kinds;
                int roll = random.nextInt(100);
                if (roll < 40) {
                    kinds = 1;
                } else if (roll < 75) {
                    kinds = 2;
                } else if (roll < 93) {
                    kinds = 3;
                } else {
                    kinds = 4;
                }
                kinds = Math.min(kinds, sellable.size());

                List<ProductDef> pool = new ArrayList<>(sellable);
                List<PlannedLine> lines = new ArrayList<>();
                for (int i = 0; i < kinds; i++) {
                    ProductDef picked = pickWeighted(pool, random, totalWeight);
                    pool.remove(picked);
                    totalWeight -= picked.weight();
                    int qty = random.nextInt(100) < 15 ? 2 : 1;
                    lines.add(new PlannedLine(picked, qty));
                }
                totalWeight = sellable.stream().mapToInt(ProductDef::weight).sum();

                boolean member = random.nextInt(100) < 30;
                String payMethod = payMethods[random.nextInt(payMethods.length)];
                boolean refunded = (daysAgo == 18 && index == 2) || (daysAgo == 5 && index == 1);
                LocalDateTime refundedAt = refunded ? time.plusMinutes(10 + random.nextInt(31)) : null;
                orders.add(new PlannedOrder(time, lines, member, payMethod, refunded, refundedAt));
            }
        }
        return orders;
    }

    private ProductDef pickWeighted(List<ProductDef> pool, Random random, int totalWeight) {
        int roll = random.nextInt(totalWeight);
        int acc = 0;
        for (ProductDef product : pool) {
            acc += product.weight();
            if (roll < acc) {
                return product;
            }
        }
        return pool.get(pool.size() - 1);
    }

    private void seedCatalog(Connection connection, List<ProductDef> products, List<PlannedOrder> orders)
            throws SQLException {
        Map<String, Integer> netSold = new HashMap<>();
        for (PlannedOrder order : orders) {
            if (order.refunded()) {
                continue;
            }
            for (PlannedLine line : order.lines()) {
                netSold.merge(line.product().name(), line.qty(), Integer::sum);
            }
        }

        Map<String, Integer> categories = new LinkedHashMap<>();
        String[] categoryNames = {"咖啡", "茶饮", "甜点", "轻食", "季节限定", "零售"};
        for (int i = 0; i < categoryNames.length; i++) {
            categories.put(categoryNames[i], insertCategory(connection, categoryNames[i], i + 1));
        }

        LocalDateTime openedAt = LocalDate.now().minusDays(SEED_DAYS).atTime(8, 0);
        for (ProductDef product : products) {
            int initialStock = product.finalStock() + netSold.getOrDefault(product.name(), 0);
            int id = insertProduct(connection, categories.get(product.category()), product, initialStock, openedAt);
            product.id = id;
        }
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

    private int insertProduct(Connection connection, int categoryId, ProductDef product,
                              int initialStock, LocalDateTime createdAt) throws SQLException {
        int id;
        String createdText = DateTimes.TS.format(createdAt);
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO product(category_id, name, price_cents, stock, active, created_at) VALUES(?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, categoryId);
            ps.setString(2, product.name());
            ps.setInt(3, product.priceCents());
            ps.setInt(4, initialStock);
            ps.setInt(5, product.active() ? 1 : 0);
            ps.setString(6, createdText);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                id = keys.getInt(1);
            }
        }
        logStock(connection, id, initialStock, "INIT", "开业初始库存", createdText);
        return id;
    }

    private void seedOrders(Connection connection, List<PlannedOrder> orders) throws SQLException {
        Map<LocalDate, Integer> daySequence = new HashMap<>();
        for (PlannedOrder order : orders) {
            LocalDate day = order.time().toLocalDate();
            int sequence = daySequence.merge(day, 1, Integer::sum);
            String orderNo = "S" + DateTimes.COMPACT.format(day) + String.format("%03d", sequence);

            int total = 0;
            for (PlannedLine line : order.lines()) {
                total += line.product().priceCents() * line.qty();
            }
            int paid = order.member() ? (int) ((total * 9L + 5) / 10) : total;
            int discount = total - paid;

            int orderId;
            String createdAt = DateTimes.TS.format(order.time());
            String refundedAt = order.refunded() ? DateTimes.TS.format(order.refundedAt()) : null;
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO orders(order_no, created_at, total_cents, discount_cents, paid_cents,
                                       pay_method, status, refunded_at)
                    VALUES(?,?,?,?,?,?,?,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, orderNo);
                ps.setString(2, createdAt);
                ps.setInt(3, total);
                ps.setInt(4, discount);
                ps.setInt(5, paid);
                ps.setString(6, order.payMethod());
                ps.setString(7, order.refunded() ? "REFUNDED" : "PAID");
                ps.setString(8, refundedAt);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    orderId = keys.getInt(1);
                }
            }

            try (PreparedStatement itemPs = connection.prepareStatement("""
                         INSERT INTO order_item(order_id, product_id, product_name, unit_price_cents, qty, subtotal_cents)
                         VALUES(?,?,?,?,?,?)
                         """);
                 PreparedStatement stockPs = connection.prepareStatement(
                         "UPDATE product SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                for (PlannedLine line : order.lines()) {
                    ProductDef product = line.product();
                    int qty = line.qty();
                    itemPs.setInt(1, orderId);
                    itemPs.setInt(2, product.id);
                    itemPs.setString(3, product.name());
                    itemPs.setInt(4, product.priceCents());
                    itemPs.setInt(5, qty);
                    itemPs.setInt(6, product.priceCents() * qty);
                    itemPs.addBatch();

                    stockPs.setInt(1, qty);
                    stockPs.setInt(2, product.id);
                    stockPs.setInt(3, qty);
                    stockPs.executeUpdate();
                    logStock(connection, product.id, -qty, "SALE", "订单 " + orderNo, createdAt);
                }
                itemPs.executeBatch();
            }

            if (order.refunded()) {
                try (PreparedStatement stockPs = connection.prepareStatement(
                        "UPDATE product SET stock = stock + ? WHERE id = ?")) {
                    for (PlannedLine line : order.lines()) {
                        stockPs.setInt(1, line.qty());
                        stockPs.setInt(2, line.product().id);
                        stockPs.executeUpdate();
                        logStock(connection, line.product().id, line.qty(), "REFUND",
                                "退款 " + orderNo, refundedAt);
                    }
                }
            }
        }
    }

    private void logStock(Connection connection, int productId, int delta, String type,
                          String note, String createdAt) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO stock_log(product_id, change_qty, type, note, created_at) VALUES(?,?,?,?,?)")) {
            ps.setInt(1, productId);
            ps.setInt(2, delta);
            ps.setString(3, type);
            ps.setString(4, note);
            ps.setString(5, createdAt);
            ps.executeUpdate();
        }
    }

    private int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static final class ProductDef {
        private final String category;
        private final String name;
        private final int priceCents;
        private final int weight;
        private final int finalStock;
        private final boolean active;
        private int id;

        private ProductDef(String category, String name, int priceCents, int weight,
                           int finalStock, boolean active) {
            this.category = category;
            this.name = name;
            this.priceCents = priceCents;
            this.weight = weight;
            this.finalStock = finalStock;
            this.active = active;
        }

        String category() {
            return category;
        }

        String name() {
            return name;
        }

        int priceCents() {
            return priceCents;
        }

        int weight() {
            return weight;
        }

        int finalStock() {
            return finalStock;
        }

        boolean active() {
            return active;
        }
    }

    private record PlannedLine(ProductDef product, int qty) {
    }

    private record PlannedOrder(LocalDateTime time, List<PlannedLine> lines, boolean member,
                                String payMethod, boolean refunded, LocalDateTime refundedAt) {
    }
}
