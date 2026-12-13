package com.lexilearn.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.lexilearn.app.R;

/** Draws the 3-state vocabulary mastery donut chart. */
public final class DonutChartView extends View {
    private int memorizedCount;
    private int learningCount;
    private int newCount;
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint totalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private String centerLabel = "";

    public DonutChartView(Context context) { super(context); init(context); }
    public DonutChartView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(context); }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
        arcPaint.setStrokeWidth(14f * density);

        totalPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        totalPaint.setTextSize(sp(20));
        totalPaint.setFakeBoldText(true);
        totalPaint.setTextAlign(Paint.Align.CENTER);

        subPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        subPaint.setTextSize(sp(11));
        subPaint.setTextAlign(Paint.Align.CENTER);
        centerLabel = context.getString(R.string.stats_total_words_label);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setCounts(0, 0, 0);
    }

    public void setCounts(int memorized, int learning, int fresh) {
        this.memorizedCount = Math.max(0, memorized);
        this.learningCount = Math.max(0, learning);
        this.newCount = Math.max(0, fresh);
        setContentDescription(getContext().getString(R.string.chart_memory_description,
                totalCount(), memorizedCount, learningCount, newCount));
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = (int) (124 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(resolveSize(Math.max(getSuggestedMinimumWidth(),
                        size + getPaddingLeft() + getPaddingRight()), widthMeasureSpec),
                resolveSize(Math.max(getSuggestedMinimumHeight(),
                        size + getPaddingTop() + getPaddingBottom()), heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(width, height);
        if (size <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float stroke = Math.min(14 * density, size / 6);
        arcPaint.setStrokeWidth(stroke);
        float pad = stroke / 2 + Math.min(2 * density, size / 20);
        float left = getPaddingLeft() + (width - size) / 2f + pad;
        float top = getPaddingTop() + (height - size) / 2f + pad;
        bounds.set(left, top, left + size - pad * 2f, top + size - pad * 2f);

        long total = totalCount();
        if (total == 0) {
            arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.divider));
            canvas.drawArc(bounds, 0f, 360f, false, arcPaint);
        } else {
            float start = -90f;
            float memorizedSweep = 360f * memorizedCount / total;
            float learningSweep = 360f * learningCount / total;
            float newSweep = 360f - memorizedSweep - learningSweep;

            if (newCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.indigo_100));
                canvas.drawArc(bounds, start + memorizedSweep + learningSweep, newSweep, false, arcPaint);
            }
            if (learningCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.status_learning));
                canvas.drawArc(bounds, start + memorizedSweep, learningSweep, false, arcPaint);
            }
            if (memorizedCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.indigo_500));
                canvas.drawArc(bounds, start, memorizedSweep, false, arcPaint);
            }
        }

        float cx = bounds.centerX();
        float cy = bounds.centerY();
        float textWidth = Math.max(1, (bounds.width() - stroke) * 0.72f);
        String totalText = String.valueOf(total);
        totalPaint.setTextSize(sp(20));
        subPaint.setTextSize(sp(11));
        fitText(totalPaint, totalText, textWidth);
        fitText(subPaint, centerLabel, textWidth);
        float gap = Math.min(3 * density, size / 30);
        float textHeight = totalPaint.descent() - totalPaint.ascent()
                + subPaint.descent() - subPaint.ascent() + gap;
        float baseline = cy - textHeight / 2 - totalPaint.ascent();
        canvas.drawText(totalText, cx, baseline, totalPaint);
        canvas.drawText(centerLabel, cx, baseline + totalPaint.descent() + gap - subPaint.ascent(), subPaint);
    }

    private long totalCount() { return (long) memorizedCount + learningCount + newCount; }

    private static void fitText(Paint paint, String text, float width) {
        float measured = paint.measureText(text);
        if (measured > width) paint.setTextSize(paint.getTextSize() * width / measured);
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
    }
}
