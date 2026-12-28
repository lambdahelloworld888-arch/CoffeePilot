package com.maisui.cafe.ui.stats;

import com.maisui.cafe.dao.ProductDao;
import com.maisui.cafe.dao.StatsDao;
import com.maisui.cafe.model.DailySales;
import com.maisui.cafe.model.ProductSales;
import com.maisui.cafe.service.ExportService;
import com.maisui.cafe.ui.Refreshable;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.DateTimes;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** 经营统计：营业指标、每日营业额柱状图、热销商品与 CSV 导出。 */
public class StatsPanel extends JPanel implements Refreshable {

    private final StatsDao statsDao = new StatsDao();
    private final ProductDao productDao = new ProductDao();
    private final ExportService exportService = new ExportService();

    private final JComboBox<String> rangeCombo = Ui.combo(new String[]{"近 7 天", "近 30 天", "本月"}, 120);
    private final JLabel revenueValue = new JLabel("¥0.00");
    private final JLabel ordersValue = new JLabel("0 笔");
    private final JLabel averageValue = new JLabel("¥0.00");
    private final JLabel lowStockValue = new JLabel("0 个");
    private final JLabel rangeLabel = Ui.label("", Ui.font(Font.PLAIN, 11), Ui.MUTED);
    private final BarChartPanel chart = new BarChartPanel();
    private final JPanel topList = new JPanel();

    public StatsPanel() {
        setOpaque(true);
        setBackground(Ui.BG);
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));

        JButton exportButton = Ui.primaryButton("导出销售明细");
        exportButton.addActionListener(e -> export());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(rangeCombo);
        actions.add(exportButton);

        add(Ui.header("经营统计", "复盘每日营业额与热销商品，支持导出 CSV 明细", actions), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(buildKpiRow(), BorderLayout.NORTH);
        body.add(buildMain(), BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        rangeCombo.addActionListener(e -> load());
        load();
    }

    private JPanel buildKpiRow() {
        JPanel row = new JPanel(new GridLayout(1, 4, 12, 0));
        row.setOpaque(false);
        row.setPreferredSize(new Dimension(0, 98));
        row.add(kpi("营业额", revenueValue, Ui.PRIMARY));
        row.add(kpi("订单数", ordersValue, Ui.TEXT));
        row.add(kpi("客单价", averageValue, Ui.SUCCESS));
        row.add(kpi("库存预警", lowStockValue, Ui.WARN));
        return row;
    }

    private JPanel kpi(String title, JLabel value, java.awt.Color accent) {
        Ui.Card card = new Ui.Card(14);
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        value.setFont(Ui.font(Font.BOLD, 22));
        value.setForeground(accent);
        card.add(Ui.label(title, Ui.font(Font.PLAIN, 11), Ui.MUTED), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildMain() {
        JPanel main = new JPanel(new BorderLayout(14, 0));
        main.setOpaque(false);
        main.add(buildChartCard(), BorderLayout.CENTER);
        main.add(buildTopCard(), BorderLayout.EAST);
        return main;
    }

    private JPanel buildChartCard() {
        Ui.Card card = new Ui.Card();
        card.setLayout(new BorderLayout(0, 6));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.label("每日营业额", Ui.font(Font.BOLD, 15), Ui.TEXT), BorderLayout.WEST);
        head.add(rangeLabel, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);
        card.setMinimumSize(new Dimension(420, 320));
        return card;
    }

    private JPanel buildTopCard() {
        Ui.Card card = new Ui.Card();
        card.setLayout(new BorderLayout(0, 8));
        card.setPreferredSize(new Dimension(330, 0));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.label("热销商品 Top 5", Ui.font(Font.BOLD, 15), Ui.TEXT), BorderLayout.WEST);
        head.add(Ui.label("按销量排序", Ui.font(Font.PLAIN, 10), Ui.MUTED), BorderLayout.EAST);

        topList.setOpaque(false);
        topList.setLayout(new BoxLayout(topList, BoxLayout.Y_AXIS));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(topList, BorderLayout.NORTH);

        card.add(head, BorderLayout.NORTH);
        card.add(wrap, BorderLayout.CENTER);
        return card;
    }

    private void load() {
        LocalDate[] range = currentRange();
        LocalDate from = range[0];
        LocalDate to = range[1];

        List<DailySales> daily = statsDao.dailySales(from, to);
        chart.setData(daily);
        rangeLabel.setText(DateTimes.DAY.format(from) + " — " + DateTimes.DAY.format(to));

        long revenue = 0;
        int orders = 0;
        for (DailySales day : daily) {
            revenue += day.revenueCents();
            orders += day.orderCount();
        }
        revenueValue.setText(Money.symbol(revenue));
        ordersValue.setText(orders + " 笔");
        averageValue.setText(orders == 0 ? "¥0.00" : Money.symbol(Math.round(revenue / (double) orders)));
        lowStockValue.setText(productDao.countLowStock(5) + " 个");

        rebuildTop(statsDao.topProducts(from, to, 5));
    }

    private void rebuildTop(List<ProductSales> rankings) {
        topList.removeAll();
        if (rankings.isEmpty()) {
            JLabel empty = Ui.label("暂无销售记录", Ui.font(Font.PLAIN, 12), Ui.MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
            topList.add(empty);
        } else {
            int rank = 1;
            for (ProductSales item : rankings) {
                JPanel row = new JPanel(new BorderLayout(10, 0));
                row.setOpaque(false);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
                row.setBorder(BorderFactory.createEmptyBorder(7, 0, 7, 0));

                JLabel rankLabel = Ui.label(String.valueOf(rank), Ui.font(Font.BOLD, 15),
                        rank <= 3 ? Ui.PRIMARY : Ui.MUTED);
                rankLabel.setPreferredSize(new Dimension(24, 20));

                JPanel info = new JPanel();
                info.setOpaque(false);
                info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
                info.add(Ui.label(item.name(), Ui.font(Font.BOLD, 13), Ui.TEXT));
                info.add(Ui.label("销量 " + item.qty() + " 件", Ui.font(Font.PLAIN, 10), Ui.MUTED));

                JLabel revenue = Ui.label(Money.symbol(item.revenueCents()), Ui.font(Font.BOLD, 12), Ui.TEXT);

                row.add(rankLabel, BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                row.add(revenue, BorderLayout.EAST);
                topList.add(row);
                if (rank < rankings.size()) {
                    topList.add(Box.createVerticalStrut(2));
                }
                rank++;
            }
        }
        topList.revalidate();
        topList.repaint();
    }

    private LocalDate[] currentRange() {
        LocalDate today = LocalDate.now();
        return switch (rangeCombo.getSelectedIndex()) {
            case 1 -> new LocalDate[]{today.minusDays(29), today};
            case 2 -> new LocalDate[]{today.withDayOfMonth(1), today};
            default -> new LocalDate[]{today.minusDays(6), today};
        };
    }

    private void export() {
        LocalDate[] range = currentRange();
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("导出销售明细");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV 文件 (*.csv)", "csv"));
        chooser.setSelectedFile(new File("销售明细_" + DateTimes.COMPACT.format(LocalDate.now()) + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        if (!file.getFileName().toString().toLowerCase().endsWith(".csv")) {
            file = file.resolveSibling(file.getFileName() + ".csv");
        }
        try {
            int orders = exportService.exportSales(range[0], range[1], file);
            Ui.info(this, "导出成功\n订单 " + orders + " 笔\n文件：" + file.toAbsolutePath());
        } catch (IOException e) {
            Ui.error(this, "导出失败：" + e.getMessage());
        }
    }

    @Override
    public void onShow() {
        load();
    }
}
