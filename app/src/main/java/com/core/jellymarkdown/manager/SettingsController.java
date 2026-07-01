package com.core.jellymarkdown.manager;

import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.theme.ThemeColorUtils;
import com.core.jellymarkdown.theme.ThemeConfig;
import com.core.jellymarkdown.theme.ThemeRepository;

public class SettingsController {
    private final Activity activity;
    private final ThemeRepository themeRepository;

    public SettingsController(Activity activity, ThemeRepository themeRepository) {
        this.activity = activity;
        this.themeRepository = themeRepository;
    }

    public void showSettingsDialog(Runnable onThemeApplied) {
        ThemeConfig savedConfig = themeRepository.getThemeConfig();
        ThemeConfig defaultConfig = themeRepository.getDefaultConfig();

        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_settings, null);
        RadioGroup rgMode = dialogView.findViewById(R.id.rg_theme_mode);
        RadioButton rbLight = dialogView.findViewById(R.id.rb_mode_light);
        RadioButton rbDark = dialogView.findViewById(R.id.rb_mode_dark);
        EditText etBg = dialogView.findViewById(R.id.et_bg_color);
        EditText etText = dialogView.findViewById(R.id.et_text_color);

        final String[] lightColors = { savedConfig.getLightBg(), savedConfig.getLightText() };
        final String[] darkColors = { savedConfig.getDarkBg(), savedConfig.getDarkText() };
        final String savedMode = savedConfig.getMode();

        if (savedConfig.isDark()) {
            rbDark.setChecked(true);
            etBg.setText(darkColors[0]);
            etText.setText(darkColors[1]);
        } else {
            rbLight.setChecked(true);
            etBg.setText(lightColors[0]);
            etText.setText(lightColors[1]);
        }

        updatePreview(dialogView, savedConfig.isDark());

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isDark = (checkedId == R.id.rb_mode_dark);

            String bgInput = etBg.getText().toString().trim();
            String textInput = etText.getText().toString().trim();
            if (isDark) {
                if (ThemeColorUtils.isValidHex(bgInput)) lightColors[0] = bgInput;
                if (ThemeColorUtils.isValidHex(textInput)) lightColors[1] = textInput;

                etBg.setText(darkColors[0]);
                etText.setText(darkColors[1]);
            } else {
                if (ThemeColorUtils.isValidHex(bgInput)) darkColors[0] = bgInput;
                if (ThemeColorUtils.isValidHex(textInput)) darkColors[1] = textInput;

                etBg.setText(lightColors[0]);
                etText.setText(lightColors[1]);
            }
            updatePreview(dialogView, isDark);
        });

        TextWatcher colorWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updatePreview(dialogView, rbDark.isChecked());
            }
        };
        etBg.addTextChangedListener(colorWatcher);
        etText.addTextChangedListener(colorWatcher);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(dialogView)
                .setPositiveButton(activity.getString(R.string.action_apply), null)
                .setNeutralButton(activity.getString(R.string.action_restore_defaults), null)
                .setNegativeButton(activity.getString(R.string.action_cancel), null)
                .create();

        dialog.setOnShowListener(d -> {
            Button posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            posBtn.setOnClickListener(v -> {
                String bgHex = etBg.getText().toString().trim();
                String textHex = etText.getText().toString().trim();

                if (!ThemeColorUtils.isValidHex(bgHex) || !ThemeColorUtils.isValidHex(textHex)) {
                    Toast.makeText(activity, activity.getString(R.string.toast_invalid_hex), Toast.LENGTH_SHORT).show();
                    return;
                }

                boolean isDark = rbDark.isChecked();
                if (isDark) {
                    darkColors[0] = bgHex;
                    darkColors[1] = textHex;
                } else {
                    lightColors[0] = bgHex;
                    lightColors[1] = textHex;
                }

                String newMode = isDark ? ThemeConfig.MODE_DARK : ThemeConfig.MODE_LIGHT;
                boolean modeChanged = !savedMode.equals(newMode);

                themeRepository.saveThemeConfig(new ThemeConfig(
                        newMode,
                        lightColors[0],
                        lightColors[1],
                        darkColors[0],
                        darkColors[1]
                ));

                dialog.dismiss();

                if (modeChanged) {
                    activity.recreate();
                } else {
                    onThemeApplied.run();
                }
            });

            Button neutralBtn = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
            neutralBtn.setOnClickListener(v -> {
                if (rbDark.isChecked()) {
                    etBg.setText(defaultConfig.getDarkBg());
                    etText.setText(defaultConfig.getDarkText());
                } else {
                    etBg.setText(defaultConfig.getLightBg());
                    etText.setText(defaultConfig.getLightText());
                }
                Toast.makeText(activity, activity.getString(R.string.toast_restored_defaults), Toast.LENGTH_SHORT).show();
            });
        });

        dialog.show();
    }

    private void updatePreview(View dialogView, boolean isDark) {
        EditText etBg = dialogView.findViewById(R.id.et_bg_color);
        EditText etText = dialogView.findViewById(R.id.et_text_color);
        View layoutPreview = dialogView.findViewById(R.id.layout_preview_container);
        TextView tvPreviewText = dialogView.findViewById(R.id.tv_preview_text);
        TextView tvContrastWarning = dialogView.findViewById(R.id.tv_contrast_warning);

        String bgStr = etBg.getText().toString().trim();
        String textStr = etText.getText().toString().trim();

        ThemeConfig defaultConfig = themeRepository.getDefaultConfig();
        int defaultBg = Color.parseColor(isDark ? defaultConfig.getDarkBg() : defaultConfig.getLightBg());
        int defaultText = Color.parseColor(isDark ? defaultConfig.getDarkText() : defaultConfig.getLightText());

        int bgColor = ThemeColorUtils.safeParseColor(bgStr, defaultBg);
        int textColor = ThemeColorUtils.safeParseColor(textStr, defaultText);

        layoutPreview.setBackgroundColor(bgColor);
        tvPreviewText.setTextColor(textColor);

        if (ThemeColorUtils.isValidHex(bgStr) && ThemeColorUtils.isValidHex(textStr)) {
            double ratio = ThemeColorUtils.getContrastRatio(bgColor, textColor);
            tvContrastWarning.setVisibility(ratio < 3.0 ? View.VISIBLE : View.GONE);
        } else {
            tvContrastWarning.setVisibility(View.GONE);
        }
    }
}
