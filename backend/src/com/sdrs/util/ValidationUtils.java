package com.sdrs.util;

import java.util.regex.Pattern;

public final class ValidationUtils {
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\d{11}");

    private ValidationUtils() {}

    public static boolean isValidPhone(String phone) {
        return phone != null && PHONE_PATTERN.matcher(phone).matches();
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static void requireNonNegative(double value, String fieldName) {
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative: " + value);
        }
    }

    public static String sanitizeText(String input) {
        if (input == null) return "";
        return input.replace('\r', ' ')
                .replace('\n', ' ')
                .replace('|', '/')
                .replaceAll("[\\p{Cntrl}]", "")
                .trim();
    }

    public static String maskPhone(String identifier) {
        if (identifier == null || identifier.isBlank()) return "N/A";
        String trimmed = identifier.trim();
        if (isValidPhone(trimmed)) {
            return trimmed.substring(0, 4) + "****" + trimmed.substring(trimmed.length() - 3);
        }
        return trimmed;
    }
}
