package com.maisui.cafe.ui.stats;

import com.maisui.cafe.model.DailySales;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.DateTimes;
import com.maisui.cafe.util.Money;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/** 每日营业额柱状图（纯 Java2D 绘制，不依赖第三方图表库）。 */
public class BarChartPanel extends JPanel {

    private static final int LEFT = 58;
    private static final int RIGHT = 16;
    private static final int TOP = 26;
    private static final int BOTTOM = 34;

    private List<DailySales> data = List.of();
    private int hovered = -1;

    public BarChartPanel() {
        setOpaque(false);
        setToolTipText("");
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int index = indexAt(e.getX());
                if (index != hovered) {
                    hovered = index;
                    repaint();
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hovered = -1;
                repaint();
            }
        });
    }

    public void setData(List<DailySales> data) {
        this.data = data == null ? List.of() : data;
        hovered = -1;
        repaint();
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int index = indexAt(event.getX());
        if (index < 0) {
            return null;
        }
        DailySales day = data.get(index);
        return DateTimes.DAY.format(day.date()) + "　营业额 " + Money.symbol(day.revenueCents())
                + "　订单 " + day.orderCount() + " 笔";
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        if (data.isEmpty()) {
            g2.setColor(Ui.MUTED);
            g2.setFont(Ui.font(Font.PLAIN, 13));
            String text = "所选时间范围内暂无销售数据";
            int width = g2.getFontMetrics().stringWidth(text);
            g2.drawString(text, (getWidth() - width) / 2, getHeight() / 2);
            g2.dispose();
            return;
        }

        long maxRevenue = data.stream().mapToLong(DailySales::revenueCents).max().orElse(0);
        long scale = niceMax(maxRevenue);
        int plotWidth = getWidth() - LEFT - RIGHT;
        int plotHeight = getHeight() - TOP - BOTTOM;

        g2.setFont(Ui.font(Font.PLAIN, 10));
        FontMetrics metrics = g2.getFontMetrics();
        for (int i = 0; i <= 4; i++) {
            int y = TOP + plotHeight - plotHeight * i / 4;
            g2.setColor(i == 0 ? Ui.BORDER : new Color(0xF1EAE1));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(LEFT, y, getWidth() - RIGHT, y);
            String label = Money.compact(scale * i / 4);
            g2.setColor(Ui.MUTED);
            g2.drawString(label, LEFT - 10 - metrics.stringWidth(label), y + 4);
        }

        int count = data.size();
        double step = plotWidth / (double) count;
        int barWidth = (int) Math.max(6, Math.min(36, step * 0.56));
        int labelStep = Math.max(1, (int) Math.ceil(count / 8.0));

        for (int i = 0; i < count; i++) {
            DailySales day = data.get(i);
            int height = (int) Math.round(plotHeight * (day.revenueCents() / (double) scale));
            int x = (int) Math.round(LEFT + step * i + (step - barWidth) / 2);
            int y = TOP + plotHeight - height;

            if (height > 0) {
                g2.setColor(i == hovered ? Ui.PRIMARY : new Color(0xD8BFA4));
                int arc = Math.min(8, height);
                g2.fillRoundRect(x, y, barWidth, height, arc, arc);
            }

            if (count <= 10 && day.revenueCents() > 0) {
                g2.setFont(Ui.font(Font.BOLD, 10));
                String value = Money.compact(day.revenueCents());
                int valueWidth = g2.getFontMetrics().stringWidth(value);
                if (barWidth >= valueWidth - 2) {
                    g2.setColor(i == hovered ? Ui.PRIMARY : new Color(0x9A7B5C));
                    g2.drawString(value, x + (barWidth - valueWidth) / 2, y - 6);
                }
            }

            if (i % labelStep == 0 || i == count - 1) {
                g2.setFont(Ui.font(Font.PLAIN, 10));
                g2.setColor(Ui.MUTED);
                String label = DateTimes.MONTH_DAY.format(day.date());
                int labelWidth = g2.getFontMetrics().stringWidth(label);
                g2.drawString(label, (int) Math.round(LEFT + step * i + (step - labelWidth) / 2),
                        TOP + plotHeight + 20);
            }
        }
        g2.dispose();
    }

    private int indexAt(int x) {
        if (data.isEmpty() || x < LEFT) {
            return -1;
        }
        int plotWidth = getWidth() - LEFT - RIGHT;
        double step = plotWidth / (double) data.size();
        int index = (int) ((x - LEFT) / step);
        return index >= 0 && index < data.size() ? index : -1;
    }

    /** 取一个“好看”的坐标轴上限（4 等分）。 */
    private long niceMax(long max) {
        if (max <= 0) {
            return 10000;
        }
        long rough = (max + 3) / 4;
        long magnitude = (long) Math.pow(10, Math.floor(Math.log10(rough)));
        long residual = (rough + magnitude - 1) / magnitude;
        long nice = residual <= 1 ? 1 : residual <= 2 ? 2 : residual <= 3 ? 3 : residual <= 5 ? 5 : 10;
        return Math.max(5000, nice * magnitude * 4);
    }
}
