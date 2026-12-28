package com.maisui.cafe.ui.product;

import com.maisui.cafe.dao.CategoryDao;
import com.maisui.cafe.dao.ProductDao;
import com.maisui.cafe.model.Category;
import com.maisui.cafe.model.Product;
import com.maisui.cafe.service.ProductService;
import com.maisui.cafe.ui.ListTableModel;
import com.maisui.cafe.ui.Refreshable;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

/** 商品管理：查询、新增、编辑、补货、上下架、删除。 */
public class ProductPanel extends JPanel implements Refreshable {

    private final ProductDao productDao = new ProductDao();
    private final CategoryDao categoryDao = new CategoryDao();
    private final ProductService productService = new ProductService();

    private final ListTableModel<Product> model = new ListTableModel<>(
            new String[]{"ID", "商品名称", "分类", "单价", "库存", "状态"},
            product -> new Object[]{product.id(), product.name(), product.categoryName(),
                    Money.yuan(product.priceCents()), product.stock(), product.active() ? "在售" : "已下架"});
    private final JTable table = new JTable(model);
    private final JComboBox<Category> categoryCombo = new JComboBox<>();
    private final JTextField searchField = Ui.searchField("搜索商品名称", 210);
    private final JLabel footerLabel = Ui.label("共 0 个商品", Ui.font(Font.PLAIN, 11), Ui.MUTED);
    private final JButton editButton = smallButton("编辑");
    private final JButton restockButton = smallButton("补货");
    private final JButton toggleButton = smallButton("下架");
    private final JButton deleteButton = smallButton("删除");

    private List<Category> categories;

    public ProductPanel() {
        setOpaque(true);
        setBackground(Ui.BG);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));

        categories = categoryDao.findAll();
        categoryCombo.addItem(new Category(0, "全部分类"));
        for (Category category : categories) {
            categoryCombo.addItem(category);
        }
        categoryCombo.setPreferredSize(new Dimension(128, 36));
        categoryCombo.addActionListener(e -> load());

        JButton createButton = Ui.primaryButton("新增商品");
        createButton.addActionListener(e -> create());

        add(Ui.header("商品管理", "维护商品资料、库存数量与售卖状态", createButton), BorderLayout.NORTH);

        Ui.Card card = new Ui.Card();
        card.setLayout(new BorderLayout(0, 12));
        card.add(buildToolbar(), BorderLayout.NORTH);
        card.add(Ui.scroll(table), BorderLayout.CENTER);
        footerLabel.setBorder(new EmptyBorder(8, 2, 0, 0));
        card.add(footerLabel, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        styleTable();
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                load();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                load();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                load();
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    edit();
                }
            }
        });
        load();
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(searchField);
        left.add(categoryCombo);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        editButton.addActionListener(e -> edit());
        restockButton.addActionListener(e -> restock());
        toggleButton.addActionListener(e -> toggleActive());
        deleteButton.addActionListener(e -> delete());
        right.add(editButton);
        right.add(restockButton);
        right.add(toggleButton);
        right.add(deleteButton);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JButton smallButton(String text) {
        JButton button = Ui.ghostButton(text);
        button.setFont(Ui.font(Font.PLAIN, 12));
        button.setBorder(new EmptyBorder(7, 14, 7, 14));
        button.setEnabled(false);
        return button;
    }

    private void styleTable() {
        Ui.styleTable(table);
        table.setRowHeight(40);
        table.getColumnModel().getColumn(0).setPreferredWidth(60);
        table.getColumnModel().getColumn(1).setPreferredWidth(220);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(100);
        table.getColumnModel().getColumn(4).setPreferredWidth(80);
        table.getColumnModel().getColumn(5).setPreferredWidth(90);
        table.getColumnModel().getColumn(0).setCellRenderer(Ui.centerRenderer());
        table.getColumnModel().getColumn(1).setCellRenderer(Ui.leftRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(Ui.leftRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(Ui.rightRenderer());
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                int stock = (Integer) value;
                c.setForeground(stock <= 5 ? Ui.DANGER : Ui.TEXT);
                setHorizontalAlignment(RIGHT);
                setBorder(new EmptyBorder(0, 8, 0, 16));
                return c;
            }
        });
        table.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                c.setForeground("在售".equals(value) ? Ui.SUCCESS : Ui.MUTED);
                setHorizontalAlignment(CENTER);
                return c;
            }
        });
    }

    private void load() {
        Category selectedCategory = (Category) categoryCombo.getSelectedItem();
        Integer categoryId = selectedCategory == null || selectedCategory.id() == 0 ? null : selectedCategory.id();
        List<Product> products = productDao.list(categoryId, searchField.getText(), true);
        model.setData(products);
        long lowStock = products.stream().filter(p -> p.active() && p.lowStock()).count();
        footerLabel.setText("共 " + products.size() + " 个商品 · 库存预警 " + lowStock + " 个（库存 ≤ 5）");
        updateButtons();
    }

    private Product selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.getRow(row);
    }

    private void updateButtons() {
        Product product = selected();
        boolean has = product != null;
        editButton.setEnabled(has);
        restockButton.setEnabled(has);
        toggleButton.setEnabled(has);
        deleteButton.setEnabled(has);
        toggleButton.setText(has && !product.active() ? "上架" : "下架");
    }

    private void create() {
        ProductDialog dialog = new ProductDialog(SwingUtilities.getWindowAncestor(this), null, categories);
        if (dialog.showDialog()) {
            load();
        }
    }

    private void edit() {
        Product product = selected();
        if (product == null) {
            return;
        }
        ProductDialog dialog = new ProductDialog(SwingUtilities.getWindowAncestor(this), product, categories);
        if (dialog.showDialog()) {
            load();
        }
    }

    private void restock() {
        Product product = selected();
        if (product == null) {
            return;
        }
        javax.swing.JSpinner qty = new javax.swing.JSpinner(
                new javax.swing.SpinnerNumberModel(10, 1, 999, 1));
        JPanel form = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        form.add(new JLabel("当前库存 " + product.stock() + " 件"));
        form.add(new JLabel("本次到货数量"));
        form.add(qty);
        int option = javax.swing.JOptionPane.showConfirmDialog(this, form, "补货 · " + product.name(),
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (option != javax.swing.JOptionPane.OK_OPTION) {
            return;
        }
        try {
            productService.restock(product.id(), (Integer) qty.getValue(), "手动补货");
            load();
        } catch (RuntimeException e) {
            Ui.error(this, e.getMessage());
        }
    }

    private void toggleActive() {
        Product product = selected();
        if (product == null) {
            return;
        }
        try {
            productService.setActive(product.id(), !product.active());
            load();
        } catch (RuntimeException e) {
            Ui.error(this, e.getMessage());
        }
    }

    private void delete() {
        Product product = selected();
        if (product == null) {
            return;
        }
        if (!Ui.confirm(this, "确定删除「" + product.name() + "」吗？\n已有销售记录的商品不能删除。")) {
            return;
        }
        try {
            productService.delete(product.id());
            load();
        } catch (RuntimeException e) {
            Ui.error(this, e.getMessage());
        }
    }

    @Override
    public void onShow() {
        load();
    }
}
