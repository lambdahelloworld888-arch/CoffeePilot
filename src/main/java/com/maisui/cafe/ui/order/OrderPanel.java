package com.maisui.cafe.ui.order;

import com.maisui.cafe.dao.OrderDao;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.model.OrderItem;
import com.maisui.cafe.service.CheckoutService;
import com.maisui.cafe.ui.ListTableModel;
import com.maisui.cafe.ui.Refreshable;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.DateTimes;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.util.List;

/** 订单记录：按日期查询、查看明细、整单退款。 */
public class OrderPanel extends JPanel implements Refreshable {

    private final OrderDao orderDao = new OrderDao();
    private final CheckoutService checkoutService = new CheckoutService();
    private final ListTableModel<Order> orderModel = new ListTableModel<>(
            new String[]{"订单号", "下单时间", "件数", "应收", "实收", "支付", "状态"},
            order -> new Object[]{order.orderNo(), DateTimes.minute(order.createdAt()), order.itemCount(),
                    Money.yuan(order.totalCents()), Money.yuan(order.paidCents()), order.payMethod(),
                    order.refunded() ? "已退款" : "已完成"});
    private final ListTableModel<OrderItem> itemModel = new ListTableModel<>(
            new String[]{"商品", "单价", "数量", "小计"},
            item -> new Object[]{item.productName(), Money.yuan(item.unitPriceCents()), item.qty(),
                    Money.yuan(item.subtotalCents())});
    private final JTable orderTable = new JTable(orderModel);
    private final JTable itemTable = new JTable(itemModel);
    private final JComboBox<String> rangeCombo = Ui.combo(new String[]{"今天", "近 7 天", "近 30 天", "全部"}, 120);
    private final JTextField searchField = Ui.searchField("按订单号搜索", 200);
    private final JLabel summaryLabel = Ui.label("共 0 笔订单", Ui.font(Font.PLAIN, 11), Ui.MUTED);
    private final JLabel detailTitle = Ui.label("订单明细", Ui.font(Font.BOLD, 15), Ui.TEXT);
    private final JLabel detailInfo = Ui.label("选择上方订单查看商品明细", Ui.font(Font.PLAIN, 11), Ui.MUTED);
    private final JButton refundButton = Ui.dangerButton("整单退款");

    public OrderPanel() {
        setOpaque(true);
        setBackground(Ui.BG);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));

        add(Ui.header("订单记录", "按日期查看历史订单，退款会自动回滚库存", null), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(buildListCard(), BorderLayout.CENTER);
        body.add(buildDetailCard(), BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);

        rangeCombo.addActionListener(e -> loadOrders());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                loadOrders();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                loadOrders();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                loadOrders();
            }
        });
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showDetail();
            }
        });
        refundButton.addActionListener(e -> refund());
        loadOrders();
    }

    private JPanel buildListCard() {
        Ui.Card card = new Ui.Card();
        card.setLayout(new BorderLayout(0, 10));

        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(rangeCombo);
        left.add(searchField);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton refresh = Ui.ghostButton("刷新");
        refresh.setFont(Ui.font(Font.PLAIN, 12));
        refresh.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        refresh.addActionListener(e -> loadOrders());
        right.add(refresh);
        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(right, BorderLayout.EAST);

        Ui.styleTable(orderTable);
        orderTable.setRowHeight(40);
        orderTable.getColumnModel().getColumn(0).setPreferredWidth(190);
        orderTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        orderTable.getColumnModel().getColumn(2).setPreferredWidth(60);
        orderTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        orderTable.getColumnModel().getColumn(4).setPreferredWidth(90);
        orderTable.getColumnModel().getColumn(5).setPreferredWidth(80);
        orderTable.getColumnModel().getColumn(6).setPreferredWidth(90);
        orderTable.getColumnModel().getColumn(0).setCellRenderer(Ui.leftRenderer());
        orderTable.getColumnModel().getColumn(1).setCellRenderer(Ui.leftRenderer());
        orderTable.getColumnModel().getColumn(2).setCellRenderer(Ui.centerRenderer());
        orderTable.getColumnModel().getColumn(3).setCellRenderer(Ui.rightRenderer());
        orderTable.getColumnModel().getColumn(4).setCellRenderer(Ui.rightRenderer());
        orderTable.getColumnModel().getColumn(5).setCellRenderer(Ui.centerRenderer());
        orderTable.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                c.setForeground("已退款".equals(value) ? Ui.DANGER : Ui.SUCCESS);
                setHorizontalAlignment(CENTER);
                return c;
            }
        });

        card.add(toolbar, BorderLayout.NORTH);
        card.add(Ui.scroll(orderTable), BorderLayout.CENTER);
        summaryLabel.setBorder(BorderFactory.createEmptyBorder(6, 2, 0, 0));
        card.add(summaryLabel, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildDetailCard() {
        Ui.Card card = new Ui.Card();
        card.setLayout(new BorderLayout(0, 8));
        card.setPreferredSize(new Dimension(0, 280));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        detailInfo.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        texts.add(detailTitle);
        texts.add(detailInfo);
        head.add(texts, BorderLayout.WEST);

        refundButton.setFont(Ui.font(Font.BOLD, 12));
        refundButton.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        refundButton.setEnabled(false);
        head.add(refundButton, BorderLayout.EAST);

        Ui.styleTable(itemTable);
        itemTable.setRowHeight(36);
        itemTable.getColumnModel().getColumn(0).setPreferredWidth(320);
        itemTable.getColumnModel().getColumn(1).setPreferredWidth(100);
        itemTable.getColumnModel().getColumn(2).setPreferredWidth(80);
        itemTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        itemTable.getColumnModel().getColumn(0).setCellRenderer(Ui.leftRenderer());
        itemTable.getColumnModel().getColumn(1).setCellRenderer(Ui.rightRenderer());
        itemTable.getColumnModel().getColumn(2).setCellRenderer(Ui.centerRenderer());
        itemTable.getColumnModel().getColumn(3).setCellRenderer(Ui.rightRenderer());

        card.add(head, BorderLayout.NORTH);
        card.add(Ui.scroll(itemTable), BorderLayout.CENTER);
        return card;
    }

    private void loadOrders() {
        LocalDate today = LocalDate.now();
        LocalDate from;
        LocalDate to = today;
        switch (rangeCombo.getSelectedIndex()) {
            case 0 -> from = today;
            case 1 -> from = today.minusDays(6);
            case 2 -> from = today.minusDays(29);
            default -> {
                from = null;
                to = null;
            }
        }
        List<Order> orders = orderDao.list(from, to, searchField.getText());
        orderModel.setData(orders);

        int paidCount = 0;
        long revenue = 0;
        for (Order order : orders) {
            if (!order.refunded()) {
                paidCount++;
                revenue += order.paidCents();
            }
        }
        summaryLabel.setText("共 " + orders.size() + " 笔订单 · 有效 " + paidCount
                + " 笔 · 营业额 " + Money.symbol(revenue));

        if (orders.isEmpty()) {
            orderTable.clearSelection();
            showDetail();
        } else {
            orderTable.setRowSelectionInterval(0, 0);
        }
    }

    private Order selectedOrder() {
        int row = orderTable.getSelectedRow();
        return row < 0 ? null : orderModel.getRow(row);
    }

    private void showDetail() {
        Order order = selectedOrder();
        if (order == null) {
            itemModel.setData(List.of());
            detailTitle.setText("订单明细");
            detailInfo.setText("选择上方订单查看商品明细");
            refundButton.setEnabled(false);
            return;
        }
        itemModel.setData(orderDao.items(order.id()));
        detailTitle.setText("订单明细 · " + order.orderNo());
        StringBuilder info = new StringBuilder()
                .append(DateTimes.minute(order.createdAt()))
                .append(" · ").append(order.payMethod())
                .append(" · 应收 ").append(Money.symbol(order.totalCents()));
        if (order.discountCents() > 0) {
            info.append(" · 优惠 ").append(Money.symbol(order.discountCents()));
        }
        info.append(" · 实收 ").append(Money.symbol(order.paidCents()));
        if (order.refunded()) {
            info.append(" · 已退款");
        }
        detailInfo.setText(info.toString());
        refundButton.setEnabled(!order.refunded());
    }

    private void refund() {
        Order order = selectedOrder();
        if (order == null) {
            return;
        }
        if (order.refunded()) {
            Ui.info(this, "该订单已经退款");
            return;
        }
        if (!Ui.confirm(this, "确定为订单 " + order.orderNo() + " 办理退款吗？\n退款后商品库存会自动回滚。")) {
            return;
        }
        try {
            checkoutService.refund(order.id());
            Ui.info(this, "退款成功，相关商品库存已恢复");
            loadOrders();
        } catch (RuntimeException e) {
            Ui.error(this, e.getMessage());
        }
    }

    @Override
    public void onShow() {
        loadOrders();
    }
}
