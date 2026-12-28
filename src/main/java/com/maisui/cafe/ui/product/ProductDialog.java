package com.maisui.cafe.ui.product;

import com.maisui.cafe.model.Category;
import com.maisui.cafe.model.Product;
import com.maisui.cafe.service.BizException;
import com.maisui.cafe.service.ProductService;
import com.maisui.cafe.ui.Ui;
import com.maisui.cafe.util.Money;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.util.List;

/** 新增 / 编辑商品弹窗。 */
public class ProductDialog extends JDialog {

    private final ProductService service = new ProductService();
    private final Product existing;
    private final JTextField nameField = new JTextField();
    private final JComboBox<Category> categoryCombo;
    private final JTextField priceField = new JTextField();
    private final JSpinner stockSpinner = new JSpinner(new SpinnerNumberModel(20, 0, 9999, 1));
    private final JLabel errorLabel = new JLabel(" ");
    private boolean saved;

    public ProductDialog(Window owner, Product existing, List<Category> categories) {
        super(owner, existing == null ? "新增商品" : "编辑商品", ModalityType.APPLICATION_MODAL);
        this.existing = existing;
        this.categoryCombo = new JComboBox<>(categories.toArray(new Category[0]));

        setResizable(false);
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Color.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        JLabel title = Ui.label(existing == null ? "新增商品" : "编辑商品",
                Ui.font(Font.BOLD, 18), Ui.TEXT);
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        for (Category category : categories) {
            if (existing != null && category.id() == existing.categoryId()) {
                categoryCombo.setSelectedItem(category);
            }
        }
        if (existing == null) {
            categoryCombo.setSelectedIndex(0);
        }
        styleField(nameField);
        styleField(priceField);
        categoryCombo.setPreferredSize(new Dimension(200, 36));
        stockSpinner.setPreferredSize(new Dimension(120, 36));

        if (existing != null) {
            nameField.setText(existing.name());
            priceField.setText(Money.yuan(existing.priceCents()));
            stockSpinner.setValue(existing.stock());
            stockSpinner.setEnabled(false);
        }

        form.add(row("商品名称", nameField));
        form.add(row("所属分类", categoryCombo));
        form.add(row("单价（元）", priceField));
        form.add(row(existing == null ? "初始库存" : "当前库存", stockSpinner));
        JLabel hint = Ui.label(existing == null ? "库存可在后续使用「补货」调整" : "库存请使用「补货」功能调整",
                Ui.font(Font.PLAIN, 10), Ui.MUTED);
        hint.setAlignmentX(LEFT_ALIGNMENT);
        hint.setBorder(BorderFactory.createEmptyBorder(0, 84, 6, 0));
        form.add(hint);

        errorLabel.setFont(Ui.font(Font.PLAIN, 12));
        errorLabel.setForeground(Ui.DANGER);
        errorLabel.setAlignmentX(LEFT_ALIGNMENT);
        form.add(errorLabel);
        root.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton cancel = Ui.ghostButton("取消");
        cancel.addActionListener(e -> dispose());
        JButton save = Ui.primaryButton("保存");
        save.addActionListener(e -> save());
        buttons.add(cancel);
        buttons.add(save);
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(save);
        setSize(430, 395);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return saved;
    }

    private JPanel row(String labelText, java.awt.Component field) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        JLabel label = Ui.label(labelText, Ui.font(Font.PLAIN, 12), Ui.MUTED);
        label.setPreferredSize(new Dimension(72, 20));
        row.add(label, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return row;
    }

    private void styleField(JTextField field) {
        field.setPreferredSize(new Dimension(200, 36));
        field.setFont(Ui.font(Font.PLAIN, 13));
    }

    private void save() {
        try {
            int price = Money.parseYuan(priceField.getText());
            Category category = (Category) categoryCombo.getSelectedItem();
            if (category == null) {
                errorLabel.setText("请选择商品分类");
                return;
            }
            if (existing == null) {
                service.create(nameField.getText(), category.id(), price, (Integer) stockSpinner.getValue());
            } else {
                service.update(existing, nameField.getText(), category.id(), price);
            }
            saved = true;
            dispose();
        } catch (IllegalArgumentException | BizException e) {
            errorLabel.setText(e.getMessage());
        }
    }
}
