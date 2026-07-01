package com.core.jellymarkdown.theme;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowInsetsControllerCompat;

import com.core.jellymarkdown.R;

public final class ThemeApplier {
    public void updateAppColors(Activity activity, View mainLayout, TextView tvFileName, Toolbar toolbar, View layoutEditMode, EditText etMarkdownSource, boolean isDark) {
        try {
            int appBg = activity.getColor(isDark ? R.color.dark_app_bg : R.color.light_app_bg);
            int toolbarBg = activity.getColor(isDark ? R.color.dark_toolbar_bg : R.color.light_toolbar_bg);
            int toolbarText = activity.getColor(isDark ? R.color.dark_toolbar_text : R.color.light_toolbar_text);

            int editorBg = activity.getColor(isDark ? R.color.dark_editor_bg : R.color.light_editor_bg);
            int editorText = activity.getColor(isDark ? R.color.dark_editor_text : R.color.light_editor_text);
            int editorHint = activity.getColor(isDark ? R.color.dark_text_secondary : R.color.light_text_secondary);

            if (mainLayout != null) mainLayout.setBackgroundColor(appBg);
            if (tvFileName != null) {
                tvFileName.setBackgroundColor(toolbarBg);
                tvFileName.setTextColor(toolbarText);
            }

            if (toolbar != null) toolbar.setBackgroundColor(toolbarBg);

            if (layoutEditMode != null) layoutEditMode.setBackgroundColor(editorBg);
            if (etMarkdownSource != null) {
                etMarkdownSource.setTextColor(editorText);
                etMarkdownSource.setHintTextColor(editorHint);
            }

            Window window = activity.getWindow();
            if (window != null) {
                window.setStatusBarColor(toolbarBg);
                window.setNavigationBarColor(appBg);

                WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, window.getDecorView());
                controller.setAppearanceLightStatusBars(!isDark);
                controller.setAppearanceLightNavigationBars(!isDark);
            }
        } catch (Exception e) {
            // Keep theme application best-effort to avoid blocking document rendering.
        }
    }

    public void tintMenuIcons(Activity activity, Menu menu, Toolbar toolbar, boolean isDark) {
        try {
            int color = activity.getColor(isDark ? R.color.dark_toolbar_text : R.color.light_toolbar_text);

            if (toolbar != null && toolbar.getNavigationIcon() != null) {
                toolbar.getNavigationIcon().mutate().setTint(color);
            }

            if (toolbar != null) {
                toolbar.post(() -> {
                    if (toolbar.getOverflowIcon() != null) {
                        toolbar.getOverflowIcon().mutate().setTint(color);
                    }
                });
            }

            if (menu != null) {
                for (int i = 0; i < menu.size(); i++) {
                    MenuItem item = menu.getItem(i);

                    if (item.getIcon() != null) {
                        item.setIconTintList(ColorStateList.valueOf(color));
                    }

                    CharSequence title = item.getTitle();
                    if (title != null) {
                        SpannableString spannable = new SpannableString(title.toString());
                        spannable.setSpan(new ForegroundColorSpan(color), 0, spannable.length(), 0);
                        item.setTitle(spannable);
                    }
                }
            }
        } catch (Exception e) {
            // Ignore tint failures; menu actions remain usable.
        }
    }
}
