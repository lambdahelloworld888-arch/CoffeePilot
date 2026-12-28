package com.maisui.cafe.ui;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 通用只读表格模型：列名 + 一行数据的映射函数即可，
 * 收银车、商品、订单与订单明细共用同一实现。
 */
public class ListTableModel<T> extends AbstractTableModel {

    private final String[] columns;
    private final Function<T, Object[]> mapper;
    private List<T> rows = new ArrayList<>();

    public ListTableModel(String[] columns, Function<T, Object[]> mapper) {
        this.columns = columns;
        this.mapper = mapper;
    }

    public void setData(List<T> rows) {
        this.rows = rows;
        fireTableDataChanged();
    }

    public T getRow(int index) {
        return rows.get(index);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.length;
    }

    @Override
    public String getColumnName(int column) {
        return columns[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        return mapper.apply(rows.get(rowIndex))[columnIndex];
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return false;
    }
}
