package com.core.jellymarkdown.ui.colorpicker;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.theme.ThemeColorUtils;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public final class ColorPickerDialog {

    public interface OnColorSelectedListener {
        void onColorSelected(String hexColor);
    }

    private static final String[] BG_PRESETS = new String[]{
            "#FFFFFF", "#FAF9F6", "#F5ECD7", "#EDF4ED", "#EAF0F8",
            "#121318", "#1B1C22", "#101726", "#1C1917", "#000000"
    };

    private static final String[] TEXT_PRESETS = new String[]{
            "#1B1B1F", "#2D2F3A", "#3B2F2F", "#1D352B", "#0F172A",
            "#E4E2E6", "#F5F5F5", "#D8DEC9", "#BAC3FF", "#FFD7A8"
    };

    private ColorPickerDialog() {
    }

    public static void show(
            Context context,
            String title,
            String initialHex,
            String pairedHex,
            boolean isPickingBackground,
            OnColorSelectedListener listener
    ) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_color_picker, null);

        SatValView satValView = dialogView.findViewById(R.id.view_sat_val);
        HueBarView hueBarView = dialogView.findViewById(R.id.view_hue_bar);
        LinearLayout presetsRow1 = dialogView.findViewById(R.id.layout_presets_row_1);
        LinearLayout presetsRow2 = dialogView.findViewById(R.id.layout_presets_row_2);
        MaterialCardView cardPreview = dialogView.findViewById(R.id.card_picker_preview);
        TextView tvSample = dialogView.findViewById(R.id.tv_picker_preview_sample);
        TextInputLayout tilHex = dialogView.findViewById(R.id.til_picker_hex);
        TextInputEditText etHex = dialogView.findViewById(R.id.et_picker_hex);
        TextView tvContrast = dialogView.findViewById(R.id.tv_picker_contrast);

        int initialColor = ThemeColorUtils.safeParseColor(initialHex, isPickingBackground ? Color.WHITE : Color.BLACK);
        int pairedColor = ThemeColorUtils.safeParseColor(pairedHex, isPickingBackground ? Color.BLACK : Color.WHITE);

        final float[] hsv = new float[3];
        Color.colorToHSV(initialColor, hsv);
        final int[] currentColor = new int[]{initialColor};
        final boolean[] updatingText = new boolean[]{false};

        Runnable refreshUi = () -> {
            int color = currentColor[0];
            String hex = ThemeColorUtils.toHex(color);

            if (isPickingBackground) {
                cardPreview.setCardBackgroundColor(color);
                tvSample.setTextColor(pairedColor);
            } else {
                cardPreview.setCardBackgroundColor(pairedColor);
                tvSample.setTextColor(color);
            }

            double ratio = isPickingBackground
                    ? ThemeColorUtils.getContrastRatio(color, pairedColor)
                    : ThemeColorUtils.getContrastRatio(pairedColor, color);

            if (ratio < 3.0) {
                tvContrast.setText(context.getString(R.string.settings_contrast_low, ratio));
                tvContrast.setTextColor(MaterialColors.getColor(
                        context, com.google.android.material.R.attr.colorError, Color.RED));
            } else {
                tvContrast.setText(context.getString(R.string.settings_contrast_ok, ratio));
                tvContrast.setTextColor(MaterialColors.getColor(
                        context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
            }

            if (!updatingText[0]) {
                updatingText[0] = true;
                etHex.setText(hex);
                if (etHex.getText() != null) {
                    etHex.setSelection(etHex.getText().length());
                }
                tilHex.setError(null);
                updatingText[0] = false;
            }
        };

        satValView.setHue(hsv[0]);
        satValView.setSatVal(hsv[1], hsv[2]);
        hueBarView.setHue(hsv[0]);
        refreshUi.run();

        hueBarView.setOnHueChangeListener(newHue -> {
            hsv[0] = newHue;
            satValView.setHue(newHue);
            currentColor[0] = Color.HSVToColor(hsv);
            refreshUi.run();
        });

        satValView.setOnSatValChangeListener((saturation, value) -> {
            hsv[1] = saturation;
            hsv[2] = value;
            currentColor[0] = Color.HSVToColor(hsv);
            refreshUi.run();
        });

        etHex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (updatingText[0]) return;
                String input = s != null ? s.toString().trim().toUpperCase(Locale.US) : "";
                if (ThemeColorUtils.isValidHex(input)) {
                    tilHex.setError(null);
                    int parsed = Color.parseColor(input);
                    currentColor[0] = parsed;
                    Color.colorToHSV(parsed, hsv);
                    hueBarView.setHue(hsv[0]);
                    satValView.setHue(hsv[0]);
                    satValView.setSatVal(hsv[1], hsv[2]);
                    updatingText[0] = true;
                    refreshUi.run();
                    updatingText[0] = false;
                } else {
                    tilHex.setError(context.getString(R.string.toast_invalid_hex));
                }
            }
        });

        String[] presets = isPickingBackground ? BG_PRESETS : TEXT_PRESETS;
        populatePresetRow(context, presetsRow1, presets, 0, 5, hex -> {
            int parsed = Color.parseColor(hex);
            currentColor[0] = parsed;
            Color.colorToHSV(parsed, hsv);
            hueBarView.setHue(hsv[0]);
            satValView.setHue(hsv[0]);
            satValView.setSatVal(hsv[1], hsv[2]);
            refreshUi.run();
        });
        populatePresetRow(context, presetsRow2, presets, 5, 10, hex -> {
            int parsed = Color.parseColor(hex);
            currentColor[0] = parsed;
            Color.colorToHSV(parsed, hsv);
            hueBarView.setHue(hsv[0]);
            satValView.setHue(hsv[0]);
            satValView.setSatVal(hsv[1], hsv[2]);
            refreshUi.run();
        });

        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(dialogView)
                .setPositiveButton(R.string.action_select, (dialog, which) -> {
                    if (listener != null) {
                        listener.onColorSelected(ThemeColorUtils.toHex(currentColor[0]));
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private static void populatePresetRow(
            Context context,
            LinearLayout row,
            String[] presets,
            int start,
            int end,
            OnColorSelectedListener onTap
    ) {
        row.removeAllViews();
        float density = context.getResources().getDisplayMetrics().density;
        int swatchSize = Math.round(36f * density);
        int strokeColor = MaterialColors.getColor(
                context, com.google.android.material.R.attr.colorOutlineVariant, Color.GRAY);

        for (int i = start; i < end; i++) {
            final String hex = presets[i];
            int color = Color.parseColor(hex);

            LinearLayout wrapper = new LinearLayout(context);
            wrapper.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            wrapper.setGravity(Gravity.CENTER);

            View swatch = new View(context);
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(swatchSize, swatchSize);
            swatch.setLayoutParams(swatchParams);

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            circle.setStroke(Math.round(1.5f * density), strokeColor);
            swatch.setBackground(circle);
            swatch.setContentDescription(hex);
            swatch.setClickable(true);
            swatch.setFocusable(true);
            swatch.setOnClickListener(v -> onTap.onColorSelected(hex));

            wrapper.addView(swatch);
            row.addView(wrapper);
        }
    }
}
