package com.lexilearn.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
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
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setStrokeWidth(14f * density);

        totalPaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        totalPaint.setTextSize(20f * density);
        totalPaint.setFakeBoldText(true);
        totalPaint.setTextAlign(Paint.Align.CENTER);

        subPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        subPaint.setTextSize(11f * density);
        subPaint.setTextAlign(Paint.Align.CENTER);
        centerLabel = context.getString(R.string.stats_total_words_label);
    }

    public void setCounts(int memorized, int learning, int fresh) {
        this.memorizedCount = Math.max(0, memorized);
        this.learningCount = Math.max(0, learning);
        this.newCount = Math.max(0, fresh);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float pad = arcPaint.getStrokeWidth() / 2f + 4f;
        float left = (getWidth() - size) / 2f + pad;
        float top = (getHeight() - size) / 2f + pad;
        bounds.set(left, top, left + size - pad * 2f, top + size - pad * 2f);

        int total = memorizedCount + learningCount + newCount;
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
                canvas.drawArc(bounds, start + memorizedSweep + learningSweep, Math.max(2f, newSweep), false, arcPaint);
            }
            if (learningCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.status_learning));
                canvas.drawArc(bounds, start + memorizedSweep, Math.max(2f, learningSweep), false, arcPaint);
            }
            if (memorizedCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.indigo_500));
                canvas.drawArc(bounds, start, Math.max(2f, memorizedSweep), false, arcPaint);
            }
        }

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawText(String.valueOf(total), cx, cy + 2f, totalPaint);
        canvas.drawText(centerLabel, cx, cy + subPaint.getTextSize() + 4f, subPaint);
    }
}
