package com.maisui.cafe.service;

import com.maisui.cafe.dao.OrderDao;
import com.maisui.cafe.dao.ProductDao;
import com.maisui.cafe.db.DataException;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.model.CartItem;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.model.OrderItem;
import com.maisui.cafe.model.Product;
import com.maisui.cafe.util.Money;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 收银业务：结账扣库存、退款回滚库存。
 * 两个动作都在单个数据库事务内完成，出现任何异常都会整体回滚。
 */
public class CheckoutService {

    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final Database db = Database.getInstance();
    private final OrderDao orderDao = new OrderDao();
    private final ProductDao productDao = new ProductDao();

    /** 会员 9 折，返回应收金额（分）。 */
    public static int payable(int totalCents, boolean member) {
        return member ? (int) ((totalCents * 9L + 5) / 10) : totalCents;
    }

    public Order checkout(List<CartItem> cart, boolean member, String payMethod, int receivedCents) {
        if (cart == null || cart.isEmpty()) {
            throw new BizException("购物车为空，请先选择商品");
        }
        if (payMethod == null || payMethod.isBlank()) {
            throw new BizException("请选择支付方式");
        }

        LocalDateTime now = LocalDateTime.now();
        String orderNo = generateOrderNo(now);

        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                List<Line> lines = new ArrayList<>();
                int total = 0;
                for (CartItem item : cart) {
                    Product product = item.product();
                    ProductDao.StockRow row = productDao.stockRow(connection, product.id());
                    if (row == null) {
                        throw new BizException("商品「" + product.name() + "」已不存在");
                    }
                    if (!row.active()) {
                        throw new BizException("「" + row.name() + "」已下架，请从订单中移除");
                    }
                    if (row.stock() < item.qty()) {
                        throw new BizException("「" + row.name() + "」库存不足，仅剩 " + row.stock() + " 件");
                    }
                    lines.add(new Line(row, item.qty()));
                    total += row.priceCents() * item.qty();
                }

                int paid = payable(total, member);
                int discount = total - paid;
                if ("现金".equals(payMethod) && receivedCents < paid) {
                    throw new BizException("实收金额不足，还差 " + Money.symbol(paid - receivedCents));
                }

                int orderId = orderDao.insertOrder(connection, orderNo, now, total, discount, paid, payMethod);
                int itemCount = 0;
                for (Line line : lines) {
                    productDao.decreaseStock(connection, line.row().id(), line.qty());
                    orderDao.insertItem(connection, orderId, line.row().id(), line.row().name(),
                            line.row().priceCents(), line.qty());
                    productDao.logStock(connection, line.row().id(), -line.qty(), "SALE", "订单 " + orderNo);
                    itemCount += line.qty();
                }
                connection.commit();
                return new Order(orderId, orderNo, now, total, discount, paid, payMethod, "PAID", itemCount);
            } catch (SQLException | BizException e) {
                connection.rollback();
                if (e instanceof BizException biz) {
                    throw biz;
                }
                throw new DataException("结账失败", e);
            }
        } catch (SQLException e) {
            throw new DataException("结账失败", e);
        }
    }

    /** 退款：整单回滚库存，并标记订单为已退款。 */
    public void refund(int orderId) {
        try (Connection connection = db.open()) {
            connection.setAutoCommit(false);
            try {
                OrderDao.RefundRow row = orderDao.refundRow(connection, orderId);
                if (row == null) {
                    throw new BizException("订单不存在或已被删除");
                }
                if ("REFUNDED".equals(row.status())) {
                    throw new BizException("该订单已经退款，不能重复操作");
                }
                for (OrderItem item : orderDao.items(connection, orderId)) {
                    productDao.increaseStock(connection, item.productId(), item.qty());
                    productDao.logStock(connection, item.productId(), item.qty(), "REFUND",
                            "退款 " + row.orderNo());
                }
                orderDao.markRefunded(connection, orderId, LocalDateTime.now());
                connection.commit();
            } catch (SQLException | BizException e) {
                connection.rollback();
                if (e instanceof BizException biz) {
                    throw biz;
                }
                throw new DataException("退款失败", e);
            }
        } catch (SQLException e) {
            throw new DataException("退款失败", e);
        }
    }

    private String generateOrderNo(LocalDateTime now) {
        return "M" + ORDER_NO_TIME.format(now) + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }

    private record Line(ProductDao.StockRow row, int qty) {
    }
}
