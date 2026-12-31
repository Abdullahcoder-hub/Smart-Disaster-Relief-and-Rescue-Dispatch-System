package com.sdrs.ui.theme;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class FontManager {
    private static final String FAMILY = resolveFamily();

    private FontManager() {}

    private static String resolveFamily() {
        try {
            Set<String> available = Arrays.stream(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
                    .collect(Collectors.toSet());
            for (String candidate : new String[]{"Segoe UI", "Inter", "Roboto", "SansSerif"}) {
                if (available.contains(candidate)) {
                    return candidate;
                }
            }
        } catch (Exception ignored) {}
        return Font.SANS_SERIF;
    }

    public static Font h1() { return new Font(FAMILY, Font.BOLD, 22); }
    public static Font h2() { return new Font(FAMILY, Font.BOLD, 17); }
    public static Font h3() { return new Font(FAMILY, Font.BOLD, 14); }
    public static Font statValue() { return new Font(FAMILY, Font.BOLD, 26); }
    public static Font body() { return new Font(FAMILY, Font.PLAIN, 13); }
    public static Font bodyBold() { return new Font(FAMILY, Font.BOLD, 13); }
    public static Font label() { return new Font(FAMILY, Font.BOLD, 12); }
    public static Font caption() { return new Font(FAMILY, Font.PLAIN, 11); }
    public static Font sectionTag() { return new Font(FAMILY, Font.BOLD, 10); }
    public static Font mono() { return new Font(Font.MONOSPACED, Font.PLAIN, 12); }
}
