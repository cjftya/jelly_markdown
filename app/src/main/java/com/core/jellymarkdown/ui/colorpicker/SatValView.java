package com.core.jellymarkdown.ui.colorpicker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class SatValView extends View {

    public interface OnSatValChangeListener {
        void onSatValChanged(float saturation, float value);
    }

    private final Paint huePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbOuterRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbInnerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF rect = new RectF();
    private final Path clipPath = new Path();
    private final float[] hsv = new float[]{0f, 1f, 1f};

    private float cornerRadiusPx;
    private float thumbRadiusPx;
    private int lastHueWidth = -1;
    private float lastHueValue = -1f;
    private OnSatValChangeListener listener;

    public SatValView(Context context) {
        this(context, null);
    }

    public SatValView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SatValView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float density = getResources().getDisplayMetrics().density;
        cornerRadiusPx = 14f * density;
        thumbRadiusPx = 11f * density;

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.2f * density);
        borderPaint.setColor(0x33000000);

        thumbFillPaint.setStyle(Paint.Style.FILL);

        thumbOuterRingPaint.setStyle(Paint.Style.STROKE);
        thumbOuterRingPaint.setStrokeWidth(2.5f * density);
        thumbOuterRingPaint.setColor(Color.WHITE);

        thumbInnerRingPaint.setStyle(Paint.Style.STROKE);
        thumbInnerRingPaint.setStrokeWidth(1f * density);
        thumbInnerRingPaint.setColor(0x66000000);
    }

    public void setOnSatValChangeListener(@Nullable OnSatValChangeListener listener) {
        this.listener = listener;
    }

    public void setHue(float hue) {
        hsv[0] = Math.max(0f, Math.min(360f, hue));
        invalidate();
    }

    public void setSatVal(float saturation, float value) {
        hsv[1] = Math.max(0f, Math.min(1f, saturation));
        hsv[2] = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = thumbRadiusPx * 0.5f;
        rect.set(pad, pad, Math.max(pad, w - pad), Math.max(pad, h - pad));
        clipPath.reset();
        clipPath.addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW);
        valPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP
        ));
        lastHueWidth = -1;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (rect.width() <= 0 || rect.height() <= 0) return;

        int widthInt = Math.round(rect.width());
        if (lastHueWidth != widthInt || Math.abs(lastHueValue - hsv[0]) > 0.01f) {
            int pureHue = Color.HSVToColor(new float[]{hsv[0], 1f, 1f});
            huePaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.right, rect.top,
                    Color.WHITE, pureHue, Shader.TileMode.CLAMP
            ));
            lastHueWidth = widthInt;
            lastHueValue = hsv[0];
        }

        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRect(rect, huePaint);
        canvas.drawRect(rect, valPaint);
        canvas.restore();

        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint);

        float cx = rect.left + hsv[1] * rect.width();
        float cy = rect.top + (1f - hsv[2]) * rect.height();

        thumbFillPaint.setColor(Color.HSVToColor(hsv));
        canvas.drawCircle(cx, cy, thumbRadiusPx, thumbFillPaint);
        canvas.drawCircle(cx, cy, thumbRadiusPx, thumbOuterRingPaint);
        canvas.drawCircle(cx, cy, thumbRadiusPx + borderPaint.getStrokeWidth(), thumbInnerRingPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (rect.width() > 0 && rect.height() > 0) {
                float x = Math.max(rect.left, Math.min(rect.right, event.getX()));
                float y = Math.max(rect.top, Math.min(rect.bottom, event.getY()));
                hsv[1] = (x - rect.left) / rect.width();
                hsv[2] = 1f - ((y - rect.top) / rect.height());
                invalidate();
                if (listener != null) {
                    listener.onSatValChanged(hsv[1], hsv[2]);
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
