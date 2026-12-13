package com.lexilearn.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.lexilearn.app.R;
import java.util.Calendar;

/** Draws first-time vocabulary for Monday to Sunday and the daily goal using Canvas. */
public final class BarChartView extends View {
    private final int[] counts = new int[7];
    private final String[] labels = new String[7];
    private int goal = 10;
    private int todayIndex;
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
        labelPaint.setTextSize(sp(11));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        valuePaint.setTextSize(sp(11));
        valuePaint.setFakeBoldText(true);
        valuePaint.setTextAlign(Paint.Align.CENTER);

        goalPaint.setColor(ContextCompat.getColor(context, R.color.indigo_200));
        goalPaint.setStrokeWidth(1.5f * density);
        goalPaint.setPathEffect(new DashPathEffect(new float[]{8f * density, 6f * density}, 0f));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setData(null, null, goal);
    }

    public void setData(int[] weeklyCounts, String[] dayLabels, int dailyGoal) {
        int[] defaults = {R.string.day_mon, R.string.day_tue, R.string.day_wed,
                R.string.day_thu, R.string.day_fri, R.string.day_sat, R.string.day_sun};
        for (int i = 0; i < counts.length; i++) {
            counts[i] = weeklyCounts != null && i < weeklyCounts.length ? Math.max(0, weeklyCounts[i]) : 0;
            labels[i] = dayLabels != null && i < dayLabels.length && dayLabels[i] != null
                    && !dayLabels[i].trim().isEmpty() ? dayLabels[i] : getContext().getString(defaults[i]);
        }
        this.goal = Math.max(1, dailyGoal);
        int day = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        todayIndex = (day - Calendar.MONDAY + 7) % 7;
        StringBuilder description = new StringBuilder(getContext().getString(R.string.chart_week_description, goal));
        for (int i = 0; i < counts.length; i++) {
            description.append(' ').append(getContext().getString(R.string.chart_day_description, labels[i], counts[i]));
        }
        setContentDescription(description);
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        setMeasuredDimension(resolveSize(Math.max(getSuggestedMinimumWidth(),
                        (int) (280 * density) + getPaddingLeft() + getPaddingRight()), widthMeasureSpec),
                resolveSize(Math.max(getSuggestedMinimumHeight(),
                        (int) (170 * density) + getPaddingTop() + getPaddingBottom()), heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float left = getPaddingLeft() + 4 * density;
        float right = getWidth() - getPaddingRight() - 4 * density;
        float slotW = (right - left) / counts.length;
        if (slotW <= 0) return;
        labelPaint.setTextSize(sp(11));
        valuePaint.setTextSize(sp(11));
        for (int i = 0; i < counts.length; i++) {
            fitText(labelPaint, labels[i], slotW - 2 * density);
            fitText(valuePaint, String.valueOf(counts[i]), slotW - 2 * density);
        }
        float chartTop = getPaddingTop() + valuePaint.getFontSpacing() + 8 * density;
        float labelBaseline = getHeight() - getPaddingBottom() - labelPaint.descent() - 2 * density;
        float chartBottom = labelBaseline + labelPaint.ascent() - 8 * density;
        float chartH = chartBottom - chartTop;
        if (chartH <= 0) return;

        int maxVal = goal;
        for (int c : counts) if (c > maxVal) maxVal = c;
        if (maxVal <= 0) maxVal = 1;

        float goalY = chartBottom - chartH * ((float) goal / maxVal);
        canvas.drawLine(left, goalY, right, goalY, goalPaint);

        float barW = Math.min(26f * density, slotW * 0.52f);
        float radius = 8f * density;

        int activeColor = ContextCompat.getColor(getContext(), R.color.indigo_500);
        int softColor = ContextCompat.getColor(getContext(), R.color.indigo_100);

        for (int i = 0; i < 7; i++) {
            float cx = left + slotW * (i + 0.5f);
            float ratio = (float) counts[i] / maxVal;
            float top = chartBottom - chartH * ratio;

            if (counts[i] > 0) {
                barPaint.setColor(i == todayIndex ? activeColor : softColor);
                rect.set(cx - barW / 2f, top, cx + barW / 2f, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, barPaint);
            }
            canvas.drawText(String.valueOf(counts[i]), cx, top - 5f * density, valuePaint);
            canvas.drawText(labels[i], cx, labelBaseline, labelPaint);
        }
    }

    private static void fitText(Paint paint, String text, float width) {
        float measured = paint.measureText(text);
        if (measured > width && width > 0) paint.setTextSize(paint.getTextSize() * width / measured);
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
    }
}
