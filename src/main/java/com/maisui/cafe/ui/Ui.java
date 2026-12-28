package com.maisui.cafe.ui;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 界面公共样式：配色、字体、圆角卡片、按钮、表格。 */
public final class Ui {

    public static final Color PRIMARY = new Color(0x7A5230);
    public static final Color PRIMARY_HOVER = new Color(0x8B5E3C);
    public static final Color PRIMARY_PRESSED = new Color(0x65431F);
    public static final Color SIDEBAR = new Color(0x2E2118);
    public static final Color SIDEBAR_TEXT = new Color(0xEDE3D8);
    public static final Color SIDEBAR_MUTED = new Color(0xB8A695);
    public static final Color BG = new Color(0xF6F1EA);
    public static final Color CARD = Color.WHITE;
    public static final Color TEXT = new Color(0x3B3129);
    public static final Color MUTED = new Color(0x8B7F72);
    public static final Color BORDER = new Color(0xE7DCD0);
    public static final Color SELECTION = new Color(0xF1E5D7);
    public static final Color DANGER = new Color(0xB4432F);
    public static final Color SUCCESS = new Color(0x2F7D4F);
    public static final Color WARN = new Color(0xB4761F);

    private static Font base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);

    private Ui() {
    }

    public static void installDefaults() {
        base = pickBaseFont();
        UIManager.put("defaultFont", base);
        UIManager.put("Component.accentColor", PRIMARY);
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 10);
        UIManager.put("Panel.background", BG);
        UIManager.put("Table.showHorizontalLines", false);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.selectionBackground", SELECTION);
        UIManager.put("Table.selectionInactiveBackground", SELECTION);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.selectionInactiveForeground", TEXT);
        UIManager.put("TableHeader.background", new Color(0xFAF6F0));
        UIManager.put("TableHeader.separatorColor", BORDER);
        UIManager.put("TableHeader.bottomSeparatorColor", BORDER);
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
    }

    private static Font pickBaseFont() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        String[] preferred = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
                "Noto Sans CJK SC", "Noto Sans SC", "Source Han Sans SC", "WenQuanYi Micro Hei"};
        for (String name : preferred) {
            if (available.contains(name)) {
                return new Font(name, Font.PLAIN, 13);
            }
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }

    public static Font font(int style, float size) {
        return base.deriveFont(style, size);
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JPanel header(String title, String subtitle, JComponent right) {
        JPanel panel = new JPanel(new BorderLayout(12, 0));
        panel.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new javax.swing.BoxLayout(texts, javax.swing.BoxLayout.Y_AXIS));
        JLabel titleLabel = label(title, font(Font.BOLD, 21), TEXT);
        JLabel subLabel = label(subtitle, font(Font.PLAIN, 12), MUTED);
        subLabel.setBorder(new EmptyBorder(4, 0, 0, 0));
        texts.add(titleLabel);
        texts.add(subLabel);
        panel.add(texts, BorderLayout.WEST);
        if (right != null) {
            JPanel wrap = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
            wrap.setOpaque(false);
            wrap.add(right);
            panel.add(wrap, BorderLayout.EAST);
        }
        panel.setBorder(new EmptyBorder(0, 0, 16, 0));
        return panel;
    }

    public static JTextField searchField(String placeholder, int width) {
        JTextField field = new JTextField();
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        field.setPreferredSize(new Dimension(width, 36));
        field.setFont(font(Font.PLAIN, 13));
        return field;
    }

    public static <T> JComboBox<T> combo(T[] items, int width) {
        JComboBox<T> combo = new JComboBox<>(items);
        combo.setPreferredSize(new Dimension(width, 36));
        combo.setFont(font(Font.PLAIN, 13));
        return combo;
    }

    public static JScrollPane scroll(Component view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getViewport().setBackground(CARD);
        pane.setBackground(CARD);
        pane.getVerticalScrollBar().setUnitIncrement(18);
        return pane;
    }

    public static JScrollPane scrollTransparent(Component view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        pane.getVerticalScrollBar().setUnitIncrement(18);
        return pane;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(38);
        table.setFont(font(Font.PLAIN, 13));
        table.setForeground(TEXT);
        table.setBackground(CARD);
        table.setSelectionBackground(SELECTION);
        table.setSelectionForeground(TEXT);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setFocusable(false);
        JTableHeader header = table.getTableHeader();
        header.setFont(font(Font.BOLD, 12));
        header.setForeground(MUTED);
        header.setBackground(new Color(0xFAF6F0));
        header.setPreferredSize(new Dimension(0, 38));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
    }

    public static DefaultTableCellRenderer leftRenderer() {
        return textRenderer(JLabel.LEFT, new EmptyBorder(0, 14, 0, 8));
    }

    public static DefaultTableCellRenderer rightRenderer() {
        return textRenderer(JLabel.RIGHT, new EmptyBorder(0, 8, 0, 16));
    }

    public static DefaultTableCellRenderer centerRenderer() {
        return textRenderer(JLabel.CENTER, new EmptyBorder(0, 8, 0, 8));
    }

    /** 统一文字颜色，避免未聚焦的选中行变浅看不清。 */
    private static DefaultTableCellRenderer textRenderer(int alignment, EmptyBorder padding) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus,
                        row, column);
                component.setForeground(TEXT);
                return component;
            }
        };
        renderer.setHorizontalAlignment(alignment);
        renderer.setBorder(padding);
        return renderer;
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "操作未完成", JOptionPane.WARNING_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "提示", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "请确认",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static String ellipsis(String text, FontMetrics metrics, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String result = text;
        while (result.length() > 1 && metrics.stringWidth(result + "…") > width) {
            result = result.substring(0, result.length() - 1);
        }
        return result + "…";
    }

    /** 圆角白色卡片容器。 */
    public static class Card extends JPanel {
        private final int arc;

        public Card() {
            this(14);
        }

        public Card(int arc) {
            this.arc = arc;
            setOpaque(false);
            setBorder(new EmptyBorder(16, 18, 16, 18));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(CARD);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 自绘按钮，避免不同系统外观导致的样式差异。 */
    public static final class AppButton extends JButton {
        private final Color fill;
        private final Color hover;
        private final Color pressed;
        private final Color outline;
        private boolean hovered;

        private AppButton(String text, Color fill, Color foreground, Color hover, Color pressed, Color outline) {
            super(text);
            this.fill = fill;
            this.hover = hover;
            this.pressed = pressed;
            this.outline = outline;
            setFont(font(Font.BOLD, 13));
            setForeground(foreground);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(9, 16, 9, 16));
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
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color color;
            if (!isEnabled()) {
                color = new Color(0xD8CCC0);
            } else if (getModel().isArmed()) {
                color = pressed;
            } else if (hovered) {
                color = hover;
            } else {
                color = fill;
            }
            g2.setColor(color);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            if (outline != null) {
                g2.setColor(outline);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Color getForeground() {
            return isEnabled() ? super.getForeground() : new Color(0x8A7765);
        }
    }

    public static JButton primaryButton(String text) {
        return new AppButton(text, PRIMARY, Color.WHITE, PRIMARY_HOVER, PRIMARY_PRESSED, null);
    }

    public static JButton ghostButton(String text) {
        return new AppButton(text, Color.WHITE, new Color(0x5C4A3A), new Color(0xF8F1E8),
                new Color(0xEFE3D5), BORDER);
    }

    public static JButton dangerButton(String text) {
        return new AppButton(text, DANGER, Color.WHITE, new Color(0xC1523D),
                new Color(0x973523), null);
    }

    /** 胶囊筛选按钮（分类、支付方式共用）。 */
    public static final class Chip extends JToggleButton {
        private boolean hovered;

        public Chip(String text) {
            super(text);
            setFont(font(Font.PLAIN, 13));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(7, 16, 7, 16));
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
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (isSelected()) {
                g2.setColor(PRIMARY);
            } else if (hovered) {
                g2.setColor(new Color(0xF3E9DD));
            } else {
                g2.setColor(CARD);
            }
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
            if (!isSelected()) {
                g2.setColor(BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
            }
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Color getForeground() {
            return isSelected() ? Color.WHITE : TEXT;
        }
    }
}
