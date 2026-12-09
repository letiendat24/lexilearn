package com.lexilearn.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.lexilearn.app.R;

/** Draws the 7-day activity bar chart and daily goal threshold line. */
public final class BarChartView extends View {
    private final int[] counts = new int[7];
    private final String[] labels = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private int goal = 10;
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public BarChartView(Context context) { super(context); init(context); }
    public BarChartView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(context); }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        labelPaint.setTextSize(11f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        valuePaint.setTextSize(11f * density);
        valuePaint.setFakeBoldText(true);
        valuePaint.setTextAlign(Paint.Align.CENTER);

        goalPaint.setColor(ContextCompat.getColor(context, R.color.indigo_200));
        goalPaint.setStrokeWidth(1.5f * density);
        goalPaint.setPathEffect(new DashPathEffect(new float[]{8f * density, 6f * density}, 0f));
    }

    public void setData(int[] weeklyCounts, String[] dayLabels, int dailyGoal) {
        if (weeklyCounts != null) {
            for (int i = 0; i < 7 && i < weeklyCounts.length; i++) counts[i] = Math.max(0, weeklyCounts[i]);
        }
        if (dayLabels != null) {
            for (int i = 0; i < 7 && i < dayLabels.length; i++) labels[i] = dayLabels[i];
        }
        this.goal = Math.max(1, dailyGoal);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float topPad = 24f * density;
        float bottomPad = 26f * density;
        float sidePad = 8f * density;
        float chartH = Math.max(20f, h - topPad - bottomPad);

        int maxVal = goal;
        for (int c : counts) if (c > maxVal) maxVal = c;
        if (maxVal <= 0) maxVal = 1;

        float goalY = topPad + chartH * (1f - (float) goal / maxVal);
        canvas.drawLine(sidePad, goalY, w - sidePad, goalY, goalPaint);

        float slotW = (w - sidePad * 2f) / 7f;
        float barW = Math.min(26f * density, slotW * 0.52f);
        float radius = 8f * density;

        int activeColor = ContextCompat.getColor(getContext(), R.color.indigo_500);
        int softColor = ContextCompat.getColor(getContext(), R.color.indigo_100);
        int zeroColor = ContextCompat.getColor(getContext(), R.color.soft_tile_bg);

        for (int i = 0; i < 7; i++) {
            float cx = sidePad + slotW * (i + 0.5f);
            float ratio = (float) counts[i] / maxVal;
            float barH = counts[i] == 0 ? 6f * density : Math.max(10f * density, chartH * ratio);
            float top = topPad + chartH - barH;
            float bottom = topPad + chartH;

            barPaint.setColor(counts[i] == 0 ? zeroColor : (counts[i] >= goal ? activeColor : softColor));
            rect.set(cx - barW / 2f, top, cx + barW / 2f, bottom);
            canvas.drawRoundRect(rect, radius, radius, barPaint);

            if (counts[i] > 0) {
                canvas.drawText(String.valueOf(counts[i]), cx, top - 6f * density, valuePaint);
            }
            canvas.drawText(labels[i], cx, h - 6f * density, labelPaint);
        }
    }
}
