package com.example.evently;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class VenueOverviewView extends View {
    public interface OnZoneSelectedListener {
        void onZoneSelected(int zone, int section);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<RectF> zoneBounds = new ArrayList<>();
    private final List<String> zoneNames = new ArrayList<>();
    private OnZoneSelectedListener listener;

    public VenueOverviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextAlign(Paint.Align.CENTER);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void configure(List<String> names, OnZoneSelectedListener listener) {
        zoneNames.clear();
        zoneNames.addAll(names);
        this.listener = listener;
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, dp(26 + Math.max(1, zoneNames.size()) * 58 + 78));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        zoneBounds.clear();
        for (int i = 0; i < zoneNames.size() * 3; i++) zoneBounds.add(new RectF());
        float width = getWidth();

        for (int displayIndex = 0; displayIndex < zoneNames.size(); displayIndex++) {
            int zoneIndex = zoneNames.size() - 1 - displayIndex;
            float inset = dp(10 + Math.min(displayIndex, 3) * 5);
            float top = dp(14) + displayIndex * dp(58);
            float distance = zoneNames.size() <= 1 ? 0
                    : zoneIndex / (float) (zoneNames.size() - 1);
            int color = blendColor(0xFF8B5CE5, 0xFFD9C7F5, distance);
            float blockGap = dp(7);
            float blockWidth = (width - inset * 2 - blockGap * 2) / 3f;
            for (int section = 0; section < 3; section++) {
                float left = inset + section * (blockWidth + blockGap);
                RectF bounds = new RectF(left, top, left + blockWidth, top + dp(48));
                zoneBounds.get(zoneIndex * 3 + section).set(bounds);
                paint.setColor(color);
                paint.setShadowLayer(dp(7), 0, dp(3), 0x22000000);
                canvas.drawRoundRect(bounds, dp(12), dp(12), paint);
                paint.clearShadowLayer();
                drawSeatDots(canvas, bounds, zoneIndex < 2 ? 0x66FFFFFF : 0x447C3AED);
                paint.setColor(zoneIndex < 2 ? 0xFFFFFFFF : 0xFF24164D);
                paint.setTextSize(dp(11));
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText(zoneNames.get(zoneIndex) + " " + (char) ('A' + section),
                        bounds.centerX(), bounds.centerY() + dp(4), paint);
            }
        }

        float stageTop = dp(24 + Math.max(1, zoneNames.size()) * 58);
        RectF stage = new RectF(dp(78), stageTop, width - dp(78), stageTop + dp(58));
        paint.setColor(0xFF5B2EC7);
        paint.setShadowLayer(dp(10), 0, dp(4), 0x33000000);
        canvas.drawRoundRect(stage, dp(16), dp(16), paint);
        paint.clearShadowLayer();
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(dp(14));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        canvas.drawText("BINA", stage.centerX(), stage.centerY() + dp(5), paint);
    }

    private void drawSeatDots(Canvas canvas, RectF section, int color) {
        paint.setColor(color);
        float step = dp(9);
        int columns = Math.max(1, (int) ((section.width() - dp(16)) / step) + 1);
        int rows = Math.max(1, (int) ((section.height() - dp(16)) / step) + 1);
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                canvas.drawCircle(section.left + dp(8) + column * step,
                        section.top + dp(8) + row * step, dp(1.7f), paint);
            }
        }
    }

    private int blendColor(int start, int end, float ratio) {
        int r = (int) (((start >> 16) & 255) * (1 - ratio) + ((end >> 16) & 255) * ratio);
        int g = (int) (((start >> 8) & 255) * (1 - ratio) + ((end >> 8) & 255) * ratio);
        int b = (int) ((start & 255) * (1 - ratio) + (end & 255) * ratio);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        for (int i = 0; i < zoneBounds.size(); i++) {
            if (zoneBounds.get(i).contains(event.getX(), event.getY())) {
                if (listener != null) listener.onZoneSelected(i / 3, i % 3);
                performClick();
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
