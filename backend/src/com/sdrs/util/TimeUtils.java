package com.sdrs.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class TimeUtils {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimeUtils() {}

    public static String nowFormatted() {
        return LocalDateTime.now().format(FORMATTER);
    }

    public static String format(LocalDateTime dt) {
        return dt == null ? "N/A" : dt.format(FORMATTER);
    }
}
