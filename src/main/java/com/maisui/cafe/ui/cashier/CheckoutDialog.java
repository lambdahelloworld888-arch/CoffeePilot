package com.maisui.cafe.ui.cashier;

import com.maisui.cafe.model.CartItem;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.service.BizException;
import com.maisui.cafe.service.CheckoutService;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.List;

/** 收款弹窗：选择支付方式、录入现金实收并计算找零。 */
public class CheckoutDialog extends JDialog {

    private static final String[] METHODS = {"微信", "支付宝", "现金", "银行卡"};

    private final List<CartItem> cart;
    private final boolean member;
    private final CheckoutService service = new CheckoutService();
    private final int payableCents;
    private final JLabel changeLabel = new JLabel(" ");
    private final JLabel errorLabel = new JLabel(" ");
    private final JTextField receivedField = new JTextField();
    private final JPanel cashPanel = new JPanel(new BorderLayout(10, 8));
    private final JButton confirmButton = Ui.primaryButton("确认收款");
    private String payMethod = "微信";
    private Order result;

    public CheckoutDialog(Window owner, List<CartItem> cart, boolean member) {
        super(owner, "收款", ModalityType.APPLICATION_MODAL);
        this.cart = cart;
        this.member = member;
        int total = cart.stream().mapToInt(CartItem::subtotalCents).sum();
        this.payableCents = CheckoutService.payable(total, member);

        setResizable(false);
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Color.WHITE);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                BorderFactory.createEmptyBorder(24, 28, 20, 28)));
        root.add(buildAmount(total), BorderLayout.NORTH);
        root.add(buildPayment(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        cashPanel.setVisible(false);
        setContentPane(root);

        getRootPane().registerKeyboardAction(e -> dispose(),
                javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().setDefaultButton(confirmButton);

        pack();
        setSize(430, getHeight());
        setLocationRelativeTo(owner);
        updateChange();
    }

    /** 阻塞显示，返回收款成功的订单；取消时返回 null。 */
    public Order showDialog() {
        setVisible(true);
        return result;
    }

    private JPanel buildAmount(int totalCents) {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        JLabel caption = Ui.label("应收金额", Ui.font(Font.PLAIN, 12), Ui.MUTED);
        caption.setAlignmentX(LEFT_ALIGNMENT);
        JLabel amount = Ui.label(Money.symbol(payableCents), Ui.font(Font.BOLD, 34), Ui.PRIMARY);
        amount.setAlignmentX(LEFT_ALIGNMENT);
        amount.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));

        int qty = cart.stream().mapToInt(CartItem::qty).sum();
        String desc = "共 " + qty + " 件商品";
        if (member) {
            desc += " · 会员 9 折，已优惠 " + Money.symbol(totalCents - payableCents);
        }
        JLabel detail = Ui.label(desc, Ui.font(Font.PLAIN, 11), Ui.MUTED);
        detail.setAlignmentX(LEFT_ALIGNMENT);

        box.add(caption);
        box.add(amount);
        box.add(detail);
        box.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER));
        return box;
    }

    private JPanel buildPayment() {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        JLabel caption = Ui.label("支付方式", Ui.font(Font.BOLD, 13), Ui.TEXT);
        caption.setAlignmentX(LEFT_ALIGNMENT);

        JPanel methods = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 10));
        methods.setOpaque(false);
        methods.setAlignmentX(LEFT_ALIGNMENT);
        ButtonGroup group = new ButtonGroup();
        for (String method : METHODS) {
            Ui.Chip chip = new Ui.Chip(method);
            chip.setSelected(method.equals(payMethod));
            chip.addActionListener(e -> selectMethod(method));
            group.add(chip);
            methods.add(chip);
        }

        cashPanel.setOpaque(false);
        cashPanel.setAlignmentX(LEFT_ALIGNMENT);
        cashPanel.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        JPanel receivedRow = new JPanel(new BorderLayout(10, 0));
        receivedRow.setOpaque(false);
        receivedRow.add(Ui.label("实收现金", Ui.font(Font.PLAIN, 13), Ui.TEXT), BorderLayout.WEST);
        receivedField.setFont(Ui.font(Font.BOLD, 16));
        receivedField.setHorizontalAlignment(SwingConstants.RIGHT);
        receivedField.setPreferredSize(new Dimension(140, 38));
        receivedField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateChange();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateChange();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateChange();
            }
        });
        receivedRow.add(receivedField, BorderLayout.EAST);

        JPanel quick = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        quick.setOpaque(false);
        for (String text : new String[]{"刚好", "50", "100"}) {
            JButton button = Ui.ghostButton(text);
            button.setFont(Ui.font(Font.PLAIN, 12));
            button.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
            button.addActionListener(e -> {
                if ("刚好".equals(text)) {
                    receivedField.setText(Money.yuan(payableCents));
                } else {
                    receivedField.setText(text);
                }
            });
            quick.add(button);
        }

        changeLabel.setFont(Ui.font(Font.BOLD, 14));
        changeLabel.setForeground(Ui.SUCCESS);
        changeLabel.setAlignmentX(LEFT_ALIGNMENT);
        errorLabel.setFont(Ui.font(Font.PLAIN, 12));
        errorLabel.setForeground(Ui.DANGER);
        errorLabel.setAlignmentX(LEFT_ALIGNMENT);

        cashPanel.add(receivedRow, BorderLayout.NORTH);
        cashPanel.add(quick, BorderLayout.CENTER);

        box.add(caption);
        box.add(methods);
        box.add(cashPanel);
        box.add(changeLabel);
        box.add(errorLabel);
        return box;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.setOpaque(false);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton cancel = Ui.ghostButton("取消");
        cancel.addActionListener(e -> dispose());
        confirmButton.addActionListener(e -> confirm());
        buttons.add(cancel);
        buttons.add(confirmButton);

        footer.add(Ui.label("收款后会写入订单并自动扣减库存", Ui.font(Font.PLAIN, 10), Ui.MUTED),
                BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private void selectMethod(String method) {
        this.payMethod = method;
        boolean cash = "现金".equals(method);
        cashPanel.setVisible(cash);
        if (cash && receivedField.getText().isBlank()) {
            receivedField.setText(Money.yuan(payableCents));
        }
        pack();
        setSize(430, getHeight());
        setLocationRelativeTo(getOwner());
        updateChange();
    }

    private void updateChange() {
        if (!"现金".equals(payMethod)) {
            changeLabel.setForeground(Ui.MUTED);
            changeLabel.setText(" ");
            errorLabel.setText(" ");
            confirmButton.setEnabled(true);
            return;
        }
        try {
            int received = Money.parseYuan(receivedField.getText());
            int diff = received - payableCents;
            if (diff >= 0) {
                changeLabel.setForeground(Ui.SUCCESS);
                changeLabel.setText("找零 " + Money.symbol(diff));
                confirmButton.setEnabled(true);
            } else {
                changeLabel.setForeground(Ui.DANGER);
                changeLabel.setText("还差 " + Money.symbol(-diff));
                confirmButton.setEnabled(false);
            }
            errorLabel.setText(" ");
        } catch (IllegalArgumentException e) {
            changeLabel.setForeground(Ui.MUTED);
            changeLabel.setText("请输入实收金额");
            confirmButton.setEnabled(false);
        }
    }

    private void confirm() {
        int received;
        try {
            received = "现金".equals(payMethod) ? Money.parseYuan(receivedField.getText()) : payableCents;
        } catch (IllegalArgumentException e) {
            errorLabel.setText(e.getMessage());
            return;
        }
        try {
            Order order = service.checkout(cart, member, payMethod, received);
            result = order;
            StringBuilder message = new StringBuilder()
                    .append("收款成功\n\n订单号：").append(order.orderNo())
                    .append("\n实收：").append(Money.symbol(order.paidCents()));
            if ("现金".equals(payMethod)) {
                message.append("\n找零：").append(Money.symbol(received - order.paidCents()));
            }
            Ui.info(this, message.toString());
            dispose();
        } catch (BizException e) {
            errorLabel.setText(e.getMessage());
        } catch (RuntimeException e) {
            errorLabel.setText("结账失败：" + e.getMessage());
        }
    }
}
