package com.maisui.cafe.model;

/** 订单明细行，商品名与单价做了快照，避免商品改名影响历史订单。 */
public record OrderItem(int id, int productId, String productName,
                        int unitPriceCents, int qty, int subtotalCents) {
}
