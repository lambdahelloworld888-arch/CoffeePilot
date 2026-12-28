package com.maisui.cafe.model;

import java.time.LocalDateTime;

/** 订单主表记录，itemCount 为明细件数合计。 */
public record Order(int id, String orderNo, LocalDateTime createdAt, int totalCents, int discountCents,
                    int paidCents, String payMethod, String status, int itemCount) {

    public boolean refunded() {
        return "REFUNDED".equals(status);
    }
}
