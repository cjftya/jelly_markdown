package com.core.jellymarkdown.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

import com.core.jellymarkdown.R;

import java.util.Locale;

public final class ThemeRepository {
    private static final String PREFS_NAME = "JellyMarkDownPrefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_LIGHT_BG = "light_bg";
    private static final String KEY_LIGHT_TEXT = "light_text";
    private static final String KEY_DARK_BG = "dark_bg";
    private static final String KEY_DARK_TEXT = "dark_text";

    private final Context context;

    public ThemeRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences getSharedPreferences() {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public ThemeConfig getDefaultConfig() {
        return new ThemeConfig(
                ThemeConfig.MODE_SYSTEM,
                colorHex(R.color.light_app_bg),
                colorHex(R.color.light_text_primary),
                colorHex(R.color.dark_app_bg),
                colorHex(R.color.dark_text_primary)
        );
    }

    public ThemeConfig getThemeConfig() {
        SharedPreferences prefs = getSharedPreferences();
        ThemeConfig defaults = getDefaultConfig();
        return new ThemeConfig(
                prefs.getString(KEY_THEME_MODE, defaults.getMode()),
                prefs.getString(KEY_LIGHT_BG, defaults.getLightBg()),
                prefs.getString(KEY_LIGHT_TEXT, defaults.getLightText()),
                prefs.getString(KEY_DARK_BG, defaults.getDarkBg()),
                prefs.getString(KEY_DARK_TEXT, defaults.getDarkText())
        );
    }

    public boolean isSystemDark(Context uiContext) {
        android.content.res.Resources systemResources = android.content.res.Resources.getSystem();
        Configuration config = systemResources != null
                ? systemResources.getConfiguration()
                : (uiContext != null ? uiContext : context).getResources().getConfiguration();
        int nightModeFlags = config.uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
    }

    public boolean isDarkTheme(Context uiContext) {
        return getThemeConfig().resolveIsDark(isSystemDark(uiContext));
    }

    public void applyNightMode(ThemeConfig config) {
        int targetNightMode;
        if (config.isDarkMode()) {
            targetNightMode = AppCompatDelegate.MODE_NIGHT_YES;
        } else if (config.isLightMode()) {
            targetNightMode = AppCompatDelegate.MODE_NIGHT_NO;
        } else {
            targetNightMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
        if (AppCompatDelegate.getDefaultNightMode() != targetNightMode) {
            AppCompatDelegate.setDefaultNightMode(targetNightMode);
        }
    }

    public void saveThemeConfig(ThemeConfig config) {
        getSharedPreferences()
                .edit()
                .putString(KEY_THEME_MODE, config.getMode())
                .putString(KEY_LIGHT_BG, config.getLightBg())
                .putString(KEY_LIGHT_TEXT, config.getLightText())
                .putString(KEY_DARK_BG, config.getDarkBg())
                .putString(KEY_DARK_TEXT, config.getDarkText())
                .apply();
    }

    private String colorHex(int colorResId) {
        return String.format(Locale.US, "#%06X", 0xFFFFFF & context.getColor(colorResId));
    }
}
