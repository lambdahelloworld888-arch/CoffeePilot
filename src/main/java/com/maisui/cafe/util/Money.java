package com.maisui.cafe.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 金额工具：数据库与内存统一使用“分”，只在展示和输入时转换为元。
 */
public final class Money {

    private Money() {
    }

    /** 12.00 形式，用于表格、CSV。 */
    public static String yuan(long cents) {
        return String.format(java.util.Locale.ROOT, "%.2f", cents / 100.0);
    }

    /** ¥12.00 形式，用于标签和按钮。 */
    public static String symbol(long cents) {
        return "¥" + yuan(cents);
    }

    /** 把用户输入的元解析为分，非法输入抛出 IllegalArgumentException。 */
    public static int parseYuan(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("请输入金额");
        }
        String cleaned = text.trim().replace("¥", "").replace(",", "");
        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.signum() < 0) {
                throw new IllegalArgumentException("金额不能为负数");
            }
            return value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).intValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("金额格式不正确，例如 12.50");
        }
    }

    /** 图表坐标轴使用的紧凑金额，例如 ¥1.2k / ¥3.4万。 */
    public static String compact(long cents) {
        long yuan = cents / 100;
        if (yuan >= 10000) {
            return String.format(java.util.Locale.ROOT, "¥%.1f万", yuan / 10000.0);
        }
        if (yuan >= 1000) {
            return String.format(java.util.Locale.ROOT, "¥%.1fk", yuan / 1000.0);
        }
        return "¥" + yuan;
    }
}
