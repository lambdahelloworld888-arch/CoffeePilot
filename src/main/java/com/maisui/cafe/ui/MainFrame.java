package com.maisui.cafe.ui;

import com.maisui.cafe.db.Database;
import com.maisui.cafe.ui.cashier.CashierPanel;
import com.maisui.cafe.ui.order.OrderPanel;
import com.maisui.cafe.ui.product.ProductPanel;
import com.maisui.cafe.ui.stats.StatsPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 主窗口：左侧导航 + 右侧四个功能页 + 底部状态栏。 */
public class MainFrame extends JFrame {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final Map<String, Refreshable> pages = new LinkedHashMap<>();
    private final List<NavButton> navButtons = new ArrayList<>();
    private final JLabel clockLabel = new JLabel();

    public MainFrame() {
        setTitle("麦穗咖啡 · 收银与库存管理");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 720));
        setSize(1220, 800);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Ui.BG);

        content.setBackground(Ui.BG);
        register("cashier", "收银台", "点单收款、会员折扣、自动扣库存", new CashierPanel());
        register("products", "商品管理", "商品增删改查、上下架、补货", new ProductPanel());
        register("orders", "订单记录", "按日期查询历史订单、整单退款", new OrderPanel());
        register("stats", "经营统计", "每日营业额图表、热销排行、导出 CSV", new StatsPanel());

        add(buildSidebar(), BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        showPage("cashier");
        startClock();
    }

    private void register(String key, String title, String hint, Refreshable panel) {
        content.add((java.awt.Component) panel, key);
        pages.put(key, panel);
        NavButton button = new NavButton(title, key);
        button.setToolTipText(hint);
        navButtons.add(button);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Ui.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(212, 0));

        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBorder(new EmptyBorder(30, 24, 26, 24));
        JLabel name = Ui.label("麦穗咖啡", Ui.font(java.awt.Font.BOLD, 24), Color.WHITE);
        JLabel slogan = Ui.label("门店收银 · 库存管理", Ui.font(java.awt.Font.PLAIN, 11), Ui.SIDEBAR_MUTED);
        slogan.setBorder(new EmptyBorder(6, 0, 0, 0));
        brand.add(name);
        brand.add(slogan);
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel nav = new JPanel();
        nav.setOpaque(false);
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(new EmptyBorder(4, 14, 0, 14));
        for (NavButton button : navButtons) {
            button.setAlignmentX(LEFT_ALIGNMENT);
            nav.add(button);
            nav.add(Box.createVerticalStrut(6));
        }
        sidebar.add(nav, BorderLayout.CENTER);

        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        footer.setBorder(new EmptyBorder(0, 24, 24, 24));
        JLabel version = Ui.label("v1.0.0 · 单机版", Ui.font(java.awt.Font.PLAIN, 11), Ui.SIDEBAR_MUTED);
        JLabel offline = Ui.label("数据保存在本机，无需联网", Ui.font(java.awt.Font.PLAIN, 10),
                new Color(0x8F7E6E));
        offline.setBorder(new EmptyBorder(4, 0, 0, 0));
        footer.add(version);
        footer.add(offline);
        sidebar.add(footer, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                new EmptyBorder(7, 24, 7, 24)));

        JLabel dbLabel = Ui.label("数据文件：" + displayPath(),
                Ui.font(java.awt.Font.PLAIN, 11), Ui.MUTED);
        dbLabel.setToolTipText(Database.getInstance().getDbFile().toString());
        clockLabel.setFont(Ui.font(java.awt.Font.PLAIN, 11));
        clockLabel.setForeground(Ui.MUTED);
        clockLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        bar.add(dbLabel, BorderLayout.WEST);
        bar.add(clockLabel, BorderLayout.EAST);
        return bar;
    }

    /** 底部状态栏展示相对路径，便于在不同电脑上确认数据文件位置。 */
    private String displayPath() {
        java.nio.file.Path absolute = Database.getInstance().getDbFile();
        try {
            java.nio.file.Path working = java.nio.file.Paths.get("").toAbsolutePath().normalize();
            if (absolute.startsWith(working)) {
                return working.relativize(absolute).toString();
            }
        } catch (RuntimeException ignored) {
            // 取不到工作目录时退回绝对路径
        }
        return absolute.toString();
    }

    private void startClock() {
        Runnable tick = () -> clockLabel.setText(CLOCK.format(LocalDateTime.now()));
        tick.run();
        new Timer(1000, e -> tick.run()).start();
    }

    private void showPage(String key) {
        cardLayout.show(content, key);
        for (NavButton button : navButtons) {
            button.setActive(key.equals(button.key));
        }
        Refreshable page = pages.get(key);
        if (page != null) {
            page.onShow();
        }
    }

    /** 侧边栏导航按钮，选中时显示圆角底色。 */
    private final class NavButton extends JButton {
        private final String key;
        private boolean selected;

        private NavButton(String text, String key) {
            super(text);
            this.key = key;
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(Ui.font(java.awt.Font.PLAIN, 14));
            setForeground(Ui.SIDEBAR_TEXT);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorder(new EmptyBorder(11, 18, 11, 18));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            addActionListener(e -> showPage(key));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (!selected) {
                        setForeground(Color.WHITE);
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (!selected) {
                        setForeground(Ui.SIDEBAR_TEXT);
                    }
                }
            });
        }

        private void setActive(boolean active) {
            this.selected = active;
            setForeground(active ? Color.WHITE : Ui.SIDEBAR_TEXT);
            setFont(Ui.font(active ? java.awt.Font.BOLD : java.awt.Font.PLAIN, 14));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selected) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x7A5230));
                g2.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 10, 10);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
