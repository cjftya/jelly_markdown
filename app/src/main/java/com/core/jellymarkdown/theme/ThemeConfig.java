package com.core.jellymarkdown.theme;

public final class ThemeConfig {
    public static final String MODE_SYSTEM = "system";
    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private final String mode;
    private final String lightBg;
    private final String lightText;
    private final String darkBg;
    private final String darkText;

    public ThemeConfig(String mode, String lightBg, String lightText, String darkBg, String darkText) {
        this.mode = normalizeMode(mode);
        this.lightBg = valueOrEmpty(lightBg);
        this.lightText = valueOrEmpty(lightText);
        this.darkBg = valueOrEmpty(darkBg);
        this.darkText = valueOrEmpty(darkText);
    }

    private static String normalizeMode(String mode) {
        if (MODE_DARK.equals(mode)) {
            return MODE_DARK;
        }
        if (MODE_LIGHT.equals(mode)) {
            return MODE_LIGHT;
        }
        return MODE_SYSTEM;
    }

    private static String valueOrEmpty(String value) {
        return value != null ? value : "";
    }

    public boolean isSystemMode() {
        return MODE_SYSTEM.equals(mode);
    }

    public boolean isDarkMode() {
        return MODE_DARK.equals(mode);
    }

    public boolean isLightMode() {
        return MODE_LIGHT.equals(mode);
    }

    /**
     * Resolves whether dark styling should be active given the device's system night state.
     */
    public boolean resolveIsDark(boolean systemIsDark) {
        if (MODE_DARK.equals(mode)) {
            return true;
        }
        if (MODE_LIGHT.equals(mode)) {
            return false;
        }
        return systemIsDark;
    }

    public String getMode() {
        return mode;
    }

    public String getLightBg() {
        return lightBg;
    }

    public String getLightText() {
        return lightText;
    }

    public String getDarkBg() {
        return darkBg;
    }

    public String getDarkText() {
        return darkText;
    }

    public String getActiveBg(boolean resolvedIsDark) {
        return resolvedIsDark ? darkBg : lightBg;
    }

    public String getActiveText(boolean resolvedIsDark) {
        return resolvedIsDark ? darkText : lightText;
    }
}
