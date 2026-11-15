package com.core.jellymarkdown.manager;

import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.theme.ThemeColorUtils;
import com.core.jellymarkdown.theme.ThemeConfig;
import com.core.jellymarkdown.theme.ThemeRepository;
import com.core.jellymarkdown.ui.colorpicker.ColorPickerDialog;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class SettingsController {

    public interface SettingsCallback {
        void onThemeAppliedWithoutRecreate();
        void onSettingsDismissedWithoutApply();
    }

    private final Activity activity;
    private final ThemeRepository themeRepository;

    public SettingsController(Activity activity, ThemeRepository themeRepository) {
        this.activity = activity;
        this.themeRepository = themeRepository;
    }

    public void showSettingsDialog(SettingsCallback callback) {
        ThemeConfig savedConfig = themeRepository.getThemeConfig();
        ThemeConfig defaultConfig = themeRepository.getDefaultConfig();
        boolean systemIsDark = themeRepository.isSystemDark(activity);

        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_settings, null);
        MaterialButtonToggleGroup toggleMode = dialogView.findViewById(R.id.toggle_theme_mode);
        View layoutPaletteTarget = dialogView.findViewById(R.id.layout_palette_target);
        MaterialButtonToggleGroup togglePalette = dialogView.findViewById(R.id.toggle_palette_target);
        MaterialCardView cardPickBg = dialogView.findViewById(R.id.card_pick_bg_color);
        MaterialCardView cardPickText = dialogView.findViewById(R.id.card_pick_text_color);

        final String[] lightColors = {savedConfig.getLightBg(), savedConfig.getLightText()};
        final String[] darkColors = {savedConfig.getDarkBg(), savedConfig.getDarkText()};
        final String[] selectedMode = {savedConfig.getMode()};
        final boolean[] editingDarkPalette = {savedConfig.resolveIsDark(systemIsDark)};
        final boolean[] applied = {false};

        if (ThemeConfig.MODE_DARK.equals(selectedMode[0])) {
            toggleMode.check(R.id.btn_mode_dark);
        } else if (ThemeConfig.MODE_LIGHT.equals(selectedMode[0])) {
            toggleMode.check(R.id.btn_mode_light);
        } else {
            toggleMode.check(R.id.btn_mode_system);
        }

        togglePalette.check(editingDarkPalette[0] ? R.id.btn_palette_dark : R.id.btn_palette_light);
        layoutPaletteTarget.setVisibility(ThemeConfig.MODE_SYSTEM.equals(selectedMode[0]) ? View.VISIBLE : View.GONE);

        Runnable refreshColorsUi = () -> updateColorRowsAndPreview(
                dialogView,
                editingDarkPalette[0],
                editingDarkPalette[0] ? darkColors[0] : lightColors[0],
                editingDarkPalette[0] ? darkColors[1] : lightColors[1]
        );
        refreshColorsUi.run();

        toggleMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btn_mode_dark) {
                selectedMode[0] = ThemeConfig.MODE_DARK;
                editingDarkPalette[0] = true;
                layoutPaletteTarget.setVisibility(View.GONE);
            } else if (checkedId == R.id.btn_mode_light) {
                selectedMode[0] = ThemeConfig.MODE_LIGHT;
                editingDarkPalette[0] = false;
                layoutPaletteTarget.setVisibility(View.GONE);
            } else {
                selectedMode[0] = ThemeConfig.MODE_SYSTEM;
                layoutPaletteTarget.setVisibility(View.VISIBLE);
                editingDarkPalette[0] = (togglePalette.getCheckedButtonId() == R.id.btn_palette_dark);
            }
            refreshColorsUi.run();
        });

        togglePalette.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            editingDarkPalette[0] = (checkedId == R.id.btn_palette_dark);
            refreshColorsUi.run();
        });

        cardPickBg.setOnClickListener(v -> {
            String[] target = editingDarkPalette[0] ? darkColors : lightColors;
            ColorPickerDialog.show(
                    activity,
                    activity.getString(R.string.color_picker_pick_bg),
                    target[0],
                    target[1],
                    true,
                    hex -> {
                        target[0] = hex;
                        refreshColorsUi.run();
                    }
            );
        });

        cardPickText.setOnClickListener(v -> {
            String[] target = editingDarkPalette[0] ? darkColors : lightColors;
            ColorPickerDialog.show(
                    activity,
                    activity.getString(R.string.color_picker_pick_text),
                    target[1],
                    target[0],
                    false,
                    hex -> {
                        target[1] = hex;
                        refreshColorsUi.run();
                    }
            );
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.settings_title)
                .setIcon(R.drawable.ic_palette)
                .setView(dialogView)
                .setPositiveButton(R.string.action_apply, null)
                .setNeutralButton(R.string.action_restore_defaults, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            posBtn.setOnClickListener(v -> {
                boolean wasDark = themeRepository.isDarkTheme(activity);
                ThemeConfig newConfig = new ThemeConfig(
                        selectedMode[0],
                        lightColors[0],
                        lightColors[1],
                        darkColors[0],
                        darkColors[1]
                );
                boolean nowDark = newConfig.resolveIsDark(themeRepository.isSystemDark(activity));

                applied[0] = true;
                themeRepository.saveThemeConfig(newConfig);
                dialog.dismiss();

                themeRepository.applyNightMode(newConfig);
                if (wasDark == nowDark) {
                    callback.onThemeAppliedWithoutRecreate();
                }
            });

            Button neutralBtn = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
            neutralBtn.setOnClickListener(v -> {
                if (editingDarkPalette[0]) {
                    darkColors[0] = defaultConfig.getDarkBg();
                    darkColors[1] = defaultConfig.getDarkText();
                } else {
                    lightColors[0] = defaultConfig.getLightBg();
                    lightColors[1] = defaultConfig.getLightText();
                }
                refreshColorsUi.run();
                Toast.makeText(activity, activity.getString(R.string.toast_restored_defaults), Toast.LENGTH_SHORT).show();
            });
        });

        dialog.setOnDismissListener(d -> {
            if (!applied[0]) {
                callback.onSettingsDismissedWithoutApply();
            }
        });

        dialog.show();
    }

    private void updateColorRowsAndPreview(View dialogView, boolean isDarkPalette, String bgHex, String textHex) {
        View bgSwatch = dialogView.findViewById(R.id.view_bg_swatch);
        View textSwatch = dialogView.findViewById(R.id.view_text_swatch);
        TextView tvBgHex = dialogView.findViewById(R.id.tv_bg_hex);
        TextView tvTextHex = dialogView.findViewById(R.id.tv_text_hex);
        MaterialCardView cardPreview = dialogView.findViewById(R.id.card_preview);
        TextView tvPreviewHeading = dialogView.findViewById(R.id.tv_preview_heading);
        TextView tvPreviewText = dialogView.findViewById(R.id.tv_preview_text);
        TextView tvContrastStatus = dialogView.findViewById(R.id.tv_contrast_status);

        ThemeConfig defaultConfig = themeRepository.getDefaultConfig();
        int defaultBg = Color.parseColor(isDarkPalette ? defaultConfig.getDarkBg() : defaultConfig.getLightBg());
        int defaultText = Color.parseColor(isDarkPalette ? defaultConfig.getDarkText() : defaultConfig.getLightText());

        int bgColor = ThemeColorUtils.safeParseColor(bgHex, defaultBg);
        int textColor = ThemeColorUtils.safeParseColor(textHex, defaultText);

        applyCircleSwatch(bgSwatch, bgColor);
        applyCircleSwatch(textSwatch, textColor);
        tvBgHex.setText(ThemeColorUtils.toHex(bgColor));
        tvTextHex.setText(ThemeColorUtils.toHex(textColor));

        cardPreview.setCardBackgroundColor(bgColor);
        tvPreviewHeading.setTextColor(textColor);
        tvPreviewText.setTextColor(textColor);

        double ratio = ThemeColorUtils.getContrastRatio(bgColor, textColor);
        if (ratio < 3.0) {
            tvContrastStatus.setText(activity.getString(R.string.settings_contrast_low, ratio));
            tvContrastStatus.setTextColor(MaterialColors.getColor(
                    activity, com.google.android.material.R.attr.colorError, Color.RED));
        } else {
            tvContrastStatus.setText(activity.getString(R.string.settings_contrast_ok, ratio));
            tvContrastStatus.setTextColor(MaterialColors.getColor(
                    activity, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
        }
    }

    private void applyCircleSwatch(View swatchView, int fillColor) {
        float density = activity.getResources().getDisplayMetrics().density;
        int strokeColor = MaterialColors.getColor(
                activity, com.google.android.material.R.attr.colorOutlineVariant, Color.GRAY);

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(fillColor);
        circle.setStroke(Math.round(1.5f * density), strokeColor);
        swatchView.setBackground(circle);
    }
}
