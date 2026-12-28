package com.maisui.cafe.service;

import com.maisui.cafe.dao.OrderDao;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.model.OrderItem;
import com.maisui.cafe.util.DateTimes;
import com.maisui.cafe.util.Money;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 把所选时间段的销售明细导出为 CSV（带 BOM，Excel 直接打开不乱码）。 */
public class ExportService {

    private final OrderDao orderDao = new OrderDao();

    public int exportSales(LocalDate from, LocalDate to, Path file) throws IOException {
        List<Order> orders = orderDao.list(from, to, null);
        List<String[]> rows = new ArrayList<>();
        long revenue = 0;
        int paidOrders = 0;

        for (Order order : orders) {
            if (!order.refunded()) {
                revenue += order.paidCents();
                paidOrders++;
            }
            for (OrderItem item : orderDao.items(order.id())) {
                rows.add(new String[]{
                        order.orderNo(),
                        DateTimes.MINUTE.format(order.createdAt()),
                        item.productName(),
                        Money.yuan(item.unitPriceCents()),
                        String.valueOf(item.qty()),
                        Money.yuan(item.subtotalCents()),
                        Money.yuan(order.totalCents()),
                        Money.yuan(order.discountCents()),
                        Money.yuan(order.paidCents()),
                        order.payMethod(),
                        order.refunded() ? "已退款" : "已完成"
                });
            }
        }

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            writeRow(writer, "订单号", "下单时间", "商品", "单价", "数量", "小计",
                    "订单应收", "会员优惠", "实收", "支付方式", "订单状态");
            for (String[] row : rows) {
                writeRow(writer, row);
            }
            writer.newLine();
            writeRow(writer, "统计区间", DateTimes.DAY.format(from) + " 至 " + DateTimes.DAY.format(to),
                    "有效订单数", String.valueOf(paidOrders),
                    "有效营业额", Money.yuan(revenue));
        }
        return orders.size();
    }

    private void writeRow(BufferedWriter writer, String... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escape(values[i]));
        }
        writer.newLine();
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean needQuote = value.contains(",") || value.contains("\"") || value.contains("\n");
        String escaped = value.replace("\"", "\"\"");
        return needQuote ? '"' + escaped + '"' : escaped;
    }
}
