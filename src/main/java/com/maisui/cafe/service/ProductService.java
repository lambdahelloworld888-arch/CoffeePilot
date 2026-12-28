package com.maisui.cafe.service;

import com.maisui.cafe.dao.ProductDao;
import com.maisui.cafe.model.Product;

/** 商品管理的业务规则：名称、价格、库存校验与删除保护。 */
public class ProductService {

    private final ProductDao productDao = new ProductDao();

    public int create(String name, Integer categoryId, int priceCents, int stock) {
        validate(name, categoryId, priceCents);
        if (stock < 0) {
            throw new BizException("初始库存不能为负数");
        }
        return productDao.create(name.trim(), categoryId, priceCents, stock);
    }

    public void update(Product product, String name, Integer categoryId, int priceCents) {
        validate(name, categoryId, priceCents);
        if (!product.name().equals(name.trim()) || product.categoryId() != categoryId
                || product.priceCents() != priceCents) {
            productDao.update(product.id(), name.trim(), categoryId, priceCents);
        }
    }

    public void setActive(int productId, boolean active) {
        productDao.setActive(productId, active);
    }

    public void restock(int productId, int qty, String note) {
        if (qty <= 0) {
            throw new BizException("补货数量必须大于 0");
        }
        productDao.restock(productId, qty, note == null || note.isBlank() ? "手动补货" : note.trim());
    }

    public void delete(int productId) {
        if (productDao.hasOrderItems(productId)) {
            throw new BizException("该商品已有销售记录，不能删除；可以改为「下架」保留历史数据");
        }
        productDao.delete(productId);
    }

    private void validate(String name, Integer categoryId, int priceCents) {
        if (name == null || name.isBlank()) {
            throw new BizException("商品名称不能为空");
        }
        if (name.trim().length() > 20) {
            throw new BizException("商品名称不能超过 20 个字符");
        }
        if (categoryId == null) {
            throw new BizException("请选择商品分类");
        }
        if (priceCents <= 0) {
            throw new BizException("单价必须大于 0");
        }
    }
}
