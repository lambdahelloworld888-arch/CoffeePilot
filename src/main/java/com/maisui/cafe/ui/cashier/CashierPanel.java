package com.maisui.cafe.ui.cashier;

import com.maisui.cafe.dao.CategoryDao;
import com.maisui.cafe.dao.ProductDao;
import com.maisui.cafe.model.CartItem;
import com.maisui.cafe.model.Category;
import com.maisui.cafe.model.Order;
import com.maisui.cafe.model.Product;
import com.maisui.cafe.service.CheckoutService;
import com.maisui.cafe.ui.ListTableModel;
import com.maisui.cafe.ui.Refreshable;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

/** 收银台：左侧商品卡片，右侧当前订单与结账入口。 */
public class CashierPanel extends JPanel implements Refreshable {

    private final ProductDao productDao = new ProductDao();
    private final CategoryDao categoryDao = new CategoryDao();

    private final List<CartItem> cart = new ArrayList<>();
    private final ListTableModel<CartItem> cartModel = new ListTableModel<>(
            new String[]{"商品", "单价", "数量", "小计"},
            item -> new Object[]{item.product().name(), Money.yuan(item.product().priceCents()),
                    item.qty(), Money.yuan(item.subtotalCents())});
    private final JTable cartTable = new JTable(cartModel);
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final JPanel grid = new ProductGrid();
    private final CardLayout productCards = new CardLayout();
    private final JPanel productStack = new JPanel(productCards);
    private final CardLayout cartCards = new CardLayout();
    private final JPanel cartStack = new JPanel(cartCards);
    private final Ui.Chip memberCheck = new Ui.Chip("会员 9 折");
    private final JLabel countLabel = Ui.label("共 0 件商品", Ui.font(Font.PLAIN, 12), Ui.MUTED);
    private final JLabel totalLabel = Ui.label("¥0.00", Ui.font(Font.BOLD, 28), Ui.PRIMARY);
    private final JLabel discountLabel = Ui.label(" ", Ui.font(Font.PLAIN, 11), Ui.SUCCESS);
    private final JButton checkoutButton = Ui.primaryButton("去结账");
    private final JTextField searchField = Ui.searchField("搜索商品名称", 200);

    private int categoryId;

    public CashierPanel() {
        setOpaque(true);
        setBackground(Ui.BG);
        setLayout(new BorderLayout(16, 0));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));

        add(buildProductArea(), BorderLayout.CENTER);
        add(buildCartArea(), BorderLayout.EAST);

        loadCategories();
        refreshProducts();
        updateSummary();
    }

    private JPanel buildProductArea() {
        JPanel area = new JPanel(new BorderLayout(0, 6));
        area.setOpaque(false);
        area.add(Ui.header("收银台", "点选商品加入订单，收款后自动扣减库存", null), BorderLayout.NORTH);

        JPanel filterRow = new JPanel(new BorderLayout(12, 0));
        filterRow.setOpaque(false);
        chips.setOpaque(false);
        JPanel searchWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        searchWrap.setOpaque(false);
        searchWrap.add(searchField);
        filterRow.add(chips, BorderLayout.CENTER);
        filterRow.add(searchWrap, BorderLayout.EAST);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshProducts();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshProducts();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshProducts();
            }
        });

        grid.setLayout(new GridLayout(0, 3, 12, 12));
        grid.setBorder(BorderFactory.createEmptyBorder(12, 0, 10, 0));
        grid.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int columns = Math.max(2, grid.getWidth() / 176);
                GridLayout layout = (GridLayout) grid.getLayout();
                if (layout.getColumns() != columns) {
                    layout.setColumns(columns);
                    grid.revalidate();
                }
            }
        });
        JScrollPane scroll = Ui.scrollTransparent(grid);

        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        empty.add(Ui.label("没有找到符合条件的商品", Ui.font(Font.PLAIN, 13), Ui.MUTED));
        productStack.setOpaque(false);
        productStack.add(scroll, "list");
        productStack.add(empty, "empty");

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setOpaque(false);
        content.add(filterRow, BorderLayout.NORTH);
        content.add(productStack, BorderLayout.CENTER);
        area.add(content, BorderLayout.CENTER);
        return area;
    }

    private JPanel buildCartArea() {
        Ui.Card card = new Ui.Card(16);
        card.setLayout(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(402, 0));

        JPanel head = new JPanel(new BorderLayout(0, 4));
        head.setOpaque(false);
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.add(Ui.label("当前订单", Ui.font(Font.BOLD, 16), Ui.TEXT), BorderLayout.WEST);
        JButton clear = Ui.ghostButton("清空");
        clear.setFont(Ui.font(Font.PLAIN, 12));
        clear.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        clear.addActionListener(e -> clearCart());
        titleRow.add(clear, BorderLayout.EAST);
        head.add(titleRow, BorderLayout.NORTH);
        head.add(countLabel, BorderLayout.SOUTH);

        Ui.styleTable(cartTable);
        cartTable.setRowHeight(44);
        cartTable.getTableHeader().setPreferredSize(new Dimension(0, 34));
        cartTable.getColumnModel().getColumn(0).setPreferredWidth(150);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(70);
        cartTable.getColumnModel().getColumn(2).setPreferredWidth(54);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(80);
        cartTable.getColumnModel().getColumn(0).setCellRenderer(Ui.leftRenderer());
        cartTable.getColumnModel().getColumn(1).setCellRenderer(Ui.rightRenderer());
        cartTable.getColumnModel().getColumn(2).setCellRenderer(Ui.centerRenderer());
        cartTable.getColumnModel().getColumn(3).setCellRenderer(Ui.rightRenderer());
        JScrollPane cartScroll = Ui.scroll(cartTable);

        JPanel emptyCart = new JPanel(new GridBagLayout());
        emptyCart.setOpaque(false);
        JPanel emptyTexts = new JPanel();
        emptyTexts.setOpaque(false);
        emptyTexts.setLayout(new BoxLayout(emptyTexts, BoxLayout.Y_AXIS));
        JLabel emptyTitle = Ui.label("尚未选择商品", Ui.font(Font.BOLD, 14), Ui.MUTED);
        emptyTitle.setAlignmentX(CENTER_ALIGNMENT);
        JLabel emptyHint = Ui.label("点击左侧商品即可加入订单", Ui.font(Font.PLAIN, 11),
                new java.awt.Color(0xB0A395));
        emptyHint.setAlignmentX(CENTER_ALIGNMENT);
        emptyHint.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        emptyTexts.add(emptyTitle);
        emptyTexts.add(emptyHint);
        emptyCart.add(emptyTexts);

        cartStack.setOpaque(false);
        cartStack.add(cartScroll, "table");
        cartStack.add(emptyCart, "empty");

        card.add(head, BorderLayout.NORTH);
        card.add(cartStack, BorderLayout.CENTER);
        card.add(buildCartFooter(), BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildCartFooter() {
        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));

        JButton minus = smallButton("－");
        JButton plus = smallButton("＋");
        JButton remove = smallButton("移除");
        minus.addActionListener(e -> adjustQty(-1));
        plus.addActionListener(e -> adjustQty(1));
        remove.addActionListener(e -> removeSelected());

        JPanel ops = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ops.setOpaque(false);
        ops.setAlignmentX(LEFT_ALIGNMENT);
        ops.add(minus);
        ops.add(plus);
        ops.add(remove);
        ops.add(Ui.label("选中订单行后调整", Ui.font(Font.PLAIN, 10), Ui.MUTED));

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        totalRow.setAlignmentX(LEFT_ALIGNMENT);
        totalRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        totalRow.add(Ui.label("应收合计", Ui.font(Font.PLAIN, 12), Ui.MUTED), BorderLayout.WEST);
        totalRow.add(totalLabel, BorderLayout.EAST);

        discountLabel.setHorizontalAlignment(JLabel.RIGHT);
        discountLabel.setAlignmentX(LEFT_ALIGNMENT);
        discountLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));

        memberCheck.setFont(Ui.font(Font.PLAIN, 12));
        memberCheck.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        memberCheck.setAlignmentX(LEFT_ALIGNMENT);
        memberCheck.addActionListener(e -> updateSummary());

        checkoutButton.setAlignmentX(LEFT_ALIGNMENT);
        checkoutButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        checkoutButton.setFont(Ui.font(Font.BOLD, 15));
        checkoutButton.addActionListener(e -> doCheckout());

        footer.add(ops);
        footer.add(Box.createVerticalStrut(10));
        footer.add(totalRow);
        footer.add(discountLabel);
        footer.add(Box.createVerticalStrut(8));
        footer.add(memberCheck);
        footer.add(Box.createVerticalStrut(10));
        footer.add(checkoutButton);
        return footer;
    }

    private JButton smallButton(String text) {
        JButton button = Ui.ghostButton(text);
        button.setFont(Ui.font(Font.PLAIN, 12));
        button.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        return button;
    }

    private void loadCategories() {
        ButtonGroup group = new ButtonGroup();
        addChip(group, "全部", 0, true);
        for (Category category : categoryDao.findAll()) {
            addChip(group, category.name(), category.id(), false);
        }
    }

    private void addChip(ButtonGroup group, String text, int id, boolean selected) {
        Ui.Chip chip = new Ui.Chip(text);
        chip.setSelected(selected);
        chip.addActionListener(e -> {
            categoryId = id;
            refreshProducts();
        });
        group.add(chip);
        chips.add(chip);
    }

    private void refreshProducts() {
        List<Product> products = productDao.list(categoryId == 0 ? null : categoryId, searchField.getText(), false);
        grid.removeAll();
        for (Product product : products) {
            grid.add(new ProductCard(product, () -> addToCart(product)));
        }
        productCards.show(productStack, products.isEmpty() ? "empty" : "list");
        grid.revalidate();
        grid.repaint();
    }

    private void addToCart(Product product) {
        int index = indexOf(product.id());
        int inCart = index >= 0 ? cart.get(index).qty() : 0;
        if (inCart + 1 > product.stock()) {
            Ui.error(this, "「" + product.name() + "」库存仅剩 " + product.stock() + " 件");
            return;
        }
        if (index >= 0) {
            cart.set(index, cart.get(index).plus(1));
        } else {
            cart.add(new CartItem(product, 1));
        }
        cartModel.setData(cart);
        int last = cart.size() - 1;
        cartTable.setRowSelectionInterval(last, last);
        updateSummary();
    }

    private void adjustQty(int delta) {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "请先在订单中选择一行");
            return;
        }
        CartItem item = cart.get(row);
        int target = item.qty() + delta;
        if (target <= 0) {
            cart.remove(row);
        } else if (target > item.product().stock()) {
            Ui.error(this, "「" + item.product().name() + "」库存仅剩 " + item.product().stock() + " 件");
            return;
        } else {
            cart.set(row, item.plus(delta));
        }
        cartModel.setData(cart);
        if (!cart.isEmpty()) {
            int next = Math.min(row, cart.size() - 1);
            cartTable.setRowSelectionInterval(next, next);
        }
        updateSummary();
    }

    private void removeSelected() {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "请先在订单中选择一行");
            return;
        }
        cart.remove(row);
        cartModel.setData(cart);
        updateSummary();
    }

    private void clearCart() {
        if (cart.isEmpty()) {
            return;
        }
        cart.clear();
        cartModel.setData(cart);
        updateSummary();
    }

    private void updateSummary() {
        int count = cart.stream().mapToInt(CartItem::qty).sum();
        int total = cart.stream().mapToInt(CartItem::subtotalCents).sum();
        int payable = CheckoutService.payable(total, memberCheck.isSelected());
        int discount = total - payable;
        countLabel.setText("共 " + count + " 件商品");
        totalLabel.setText(Money.symbol(payable));
        discountLabel.setText(discount > 0 ? "会员优惠 -" + Money.symbol(discount) : " ");
        checkoutButton.setEnabled(!cart.isEmpty());
        cartCards.show(cartStack, cart.isEmpty() ? "empty" : "table");
    }

    private void doCheckout() {
        if (cart.isEmpty()) {
            return;
        }
        CheckoutDialog dialog = new CheckoutDialog(SwingUtilities.getWindowAncestor(this),
                new ArrayList<>(cart), memberCheck.isSelected());
        Order order = dialog.showDialog();
        if (order != null) {
            cart.clear();
            cartModel.setData(cart);
            updateSummary();
            refreshProducts();
        }
    }

    private int indexOf(int productId) {
        for (int i = 0; i < cart.size(); i++) {
            if (cart.get(i).product().id() == productId) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onShow() {
        refreshProducts();
    }

    /** 可随视口宽度自动换行的商品网格。 */
    private static final class ProductGrid extends JPanel implements Scrollable {

        private ProductGrid() {
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 120;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
