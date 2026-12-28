package com.maisui.cafe.model;

import java.time.LocalDate;

/** 某一天的营业额与订单数，用于柱状图。 */
public record DailySales(LocalDate date, long revenueCents, int orderCount) {
}
