package com.core.jellymarkdown.theme;

public final class ThemeConfig {
    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private final String mode;
    private final String lightBg;
    private final String lightText;
    private final String darkBg;
    private final String darkText;

    public ThemeConfig(String mode, String lightBg, String lightText, String darkBg, String darkText) {
        this.mode = MODE_DARK.equals(mode) ? MODE_DARK : MODE_LIGHT;
        this.lightBg = valueOrEmpty(lightBg);
        this.lightText = valueOrEmpty(lightText);
        this.darkBg = valueOrEmpty(darkBg);
        this.darkText = valueOrEmpty(darkText);
    }

    private static String valueOrEmpty(String value) {
        return value != null ? value : "";
    }

    public boolean isDark() {
        return MODE_DARK.equals(mode);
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

    public String getActiveBg() {
        return isDark() ? darkBg : lightBg;
    }

    public String getActiveText() {
        return isDark() ? darkText : lightText;
    }
}
