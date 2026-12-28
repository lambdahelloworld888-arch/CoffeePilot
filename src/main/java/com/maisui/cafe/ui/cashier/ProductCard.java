package com.maisui.cafe.ui.cashier;

import com.maisui.cafe.model.Product;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.Money;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** 收银台中的商品卡片，点击即加入当前订单。 */
final class ProductCard extends JPanel {

    private final Product product;
    private final Runnable onClick;
    private boolean hovered;

    ProductCard(Product product, Runnable onClick) {
        this.product = product;
        this.onClick = onClick;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(158, 96));
        setToolTipText(product.name() + " · " + Money.symbol(product.priceCents())
                + " · 库存 " + product.stock() + " 件");
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    onClick.run();
                }
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(hovered ? new Color(0xFFFBF6) : Color.WHITE);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.setColor(hovered ? Ui.PRIMARY : Ui.BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);

        g2.setFont(Ui.font(Font.BOLD, 14));
        g2.setColor(Ui.TEXT);
        String name = Ui.ellipsis(product.name(), g2.getFontMetrics(), getWidth() - 28);
        g2.drawString(name, 14, 27);

        g2.setFont(Ui.font(Font.PLAIN, 10));
        g2.setColor(Ui.MUTED);
        g2.drawString(product.categoryName(), 14, 46);

        g2.setFont(Ui.font(Font.BOLD, 18));
        g2.setColor(Ui.PRIMARY);
        g2.drawString(Money.symbol(product.priceCents()), 14, getHeight() - 16);

        String stockText = "库存 " + product.stock();
        g2.setFont(Ui.font(Font.PLAIN, 11));
        g2.setColor(product.lowStock() ? Ui.WARN : Ui.MUTED);
        int width = g2.getFontMetrics().stringWidth(stockText);
        g2.drawString(stockText, getWidth() - 14 - width, getHeight() - 16);
        g2.dispose();
    }
}
