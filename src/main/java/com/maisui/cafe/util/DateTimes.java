package com.maisui.cafe.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 统一定义项目里用到的时间格式。 */
public final class DateTimes {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("MM-dd");
    public static final DateTimeFormatter COMPACT = DateTimeFormatter.ofPattern("yyyyMMdd");
    public static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private DateTimes() {
    }

    public static String minute(LocalDateTime time) {
        return time == null ? "" : MINUTE.format(time);
    }

    public static LocalDateTime parse(String text) {
        return LocalDateTime.parse(text, TS);
    }

    public static String now() {
        return TS.format(LocalDateTime.now());
    }
}
