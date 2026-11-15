package com.core.jellymarkdown.theme;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.view.Menu;
import android.view.MenuItem;
import android.view.Window;

import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.color.MaterialColors;

public final class ThemeApplier {
    public void updateSystemBars(Activity activity, boolean isDark) {
        try {
            Window window = activity.getWindow();
            if (window != null) {
                WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, window.getDecorView());
                controller.setAppearanceLightStatusBars(!isDark);
                controller.setAppearanceLightNavigationBars(!isDark);
            }
        } catch (Exception e) {
            // Keep system bar styling best-effort to avoid blocking document rendering.
        }
    }

    public void tintMenuIcons(Activity activity, Menu menu, Toolbar toolbar) {
        try {
            int iconColor = MaterialColors.getColor(
                    activity,
                    com.google.android.material.R.attr.colorOnSurfaceVariant,
                    activity.getColor(android.R.color.darker_gray)
            );

            if (toolbar != null && toolbar.getNavigationIcon() != null) {
                toolbar.getNavigationIcon().mutate().setTint(iconColor);
            }

            if (toolbar != null) {
                toolbar.post(() -> {
                    if (toolbar.getOverflowIcon() != null) {
                        toolbar.getOverflowIcon().mutate().setTint(iconColor);
                    }
                });
            }

            if (menu != null) {
                ColorStateList tint = ColorStateList.valueOf(iconColor);
                for (int i = 0; i < menu.size(); i++) {
                    MenuItem item = menu.getItem(i);
                    if (item.getIcon() != null) {
                        item.setIconTintList(tint);
                    }
                }
            }
        } catch (Exception e) {
            // Ignore tint failures; menu actions remain usable.
        }
    }
}
