package com.maisui.cafe.dao;

import com.maisui.cafe.db.DataException;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 分类只读访问：分类由演示数据固定提供。 */
public class CategoryDao {

    private final Database db = Database.getInstance();

    public List<Category> findAll() {
        String sql = "SELECT id, name FROM category ORDER BY sort_no, id";
        try (Connection connection = db.open();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> categories = new ArrayList<>();
            while (rs.next()) {
                categories.add(new Category(rs.getInt("id"), rs.getString("name")));
            }
            return categories;
        } catch (SQLException e) {
            throw new DataException("读取商品分类失败", e);
        }
    }
}
