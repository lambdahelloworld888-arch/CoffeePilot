package com.maisui.cafe.model;

/** 收银台购物车中的一行。 */
public record CartItem(Product product, int qty) {

    public int subtotalCents() {
        return product.priceCents() * qty;
    }

    public CartItem plus(int delta) {
        return new CartItem(product, qty + delta);
    }
}
