package com.maisui.cafe.model;

/** 商品（价格单位为分）。 */
public record Product(int id, int categoryId, String categoryName, String name,
                      int priceCents, int stock, boolean active) {

    public boolean lowStock() {
        return stock <= 5;
    }
}
