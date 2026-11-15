package com.core.jellymarkdown.ui.colorpicker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class HueBarView extends View {

    public interface OnHueChangeListener {
        void onHueChanged(float hue);
    }

    private static final int[] HUE_COLORS = new int[]{
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF,
            0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF barRect = new RectF();
    private float hue = 0f;
    private float thumbRadiusPx;
    private float barHeightPx;
    private OnHueChangeListener listener;

    public HueBarView(Context context) {
        this(context, null);
    }

    public HueBarView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public HueBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float density = getResources().getDisplayMetrics().density;
        thumbRadiusPx = 12f * density;
        barHeightPx = 16f * density;

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1f * density);
        borderPaint.setColor(0x28000000);

        thumbFillPaint.setStyle(Paint.Style.FILL);

        thumbOuterPaint.setStyle(Paint.Style.STROKE);
        thumbOuterPaint.setStrokeWidth(2.5f * density);
        thumbOuterPaint.setColor(Color.WHITE);

        thumbShadowPaint.setStyle(Paint.Style.STROKE);
        thumbShadowPaint.setStrokeWidth(1f * density);
        thumbShadowPaint.setColor(0x55000000);
    }

    public void setOnHueChangeListener(@Nullable OnHueChangeListener listener) {
        this.listener = listener;
    }

    public void setHue(float hue) {
        this.hue = Math.max(0f, Math.min(360f, hue));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float horizontalPad = thumbRadiusPx + 2f;
        float centerY = h / 2f;
        float halfBar = barHeightPx / 2f;
        barRect.set(horizontalPad, centerY - halfBar, Math.max(horizontalPad, w - horizontalPad), centerY + halfBar);
        barPaint.setShader(new LinearGradient(
                barRect.left, 0f, barRect.right, 0f,
                HUE_COLORS, null, Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (barRect.width() <= 0) return;

        float radius = barRect.height() / 2f;
        canvas.drawRoundRect(barRect, radius, radius, barPaint);
        canvas.drawRoundRect(barRect, radius, radius, borderPaint);

        float cx = barRect.left + (hue / 360f) * barRect.width();
        float cy = barRect.centerY();

        thumbFillPaint.setColor(Color.HSVToColor(new float[]{hue, 1f, 1f}));
        canvas.drawCircle(cx, cy, thumbRadiusPx, thumbFillPaint);
        canvas.drawCircle(cx, cy, thumbRadiusPx, thumbOuterPaint);
        canvas.drawCircle(cx, cy, thumbRadiusPx + borderPaint.getStrokeWidth(), thumbShadowPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (barRect.width() > 0) {
                float x = Math.max(barRect.left, Math.min(barRect.right, event.getX()));
                hue = ((x - barRect.left) / barRect.width()) * 360f;
                invalidate();
                if (listener != null) {
                    listener.onHueChanged(hue);
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
