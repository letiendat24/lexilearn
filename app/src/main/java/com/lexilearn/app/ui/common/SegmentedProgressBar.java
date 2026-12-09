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

/** Draws a 3-segment rounded progress bar (memorized, learning, new) matching Stitch TopicDetail. */
public final class SegmentedProgressBar extends View {
    private int memorizedCount;
    private int learningCount;
    private int newCount;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public SegmentedProgressBar(Context context) { super(context); }
    public SegmentedProgressBar(Context context, @Nullable AttributeSet attrs) { super(context, attrs); }

    public void setCounts(int memorized, int learning, int fresh) {
        this.memorizedCount = Math.max(0, memorized);
        this.learningCount = Math.max(0, learning);
        this.newCount = Math.max(0, fresh);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;
        paint.setColor(ContextCompat.getColor(getContext(), R.color.indigo_50));
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, r, r, paint);

        int total = memorizedCount + learningCount + newCount;
        if (total == 0) return;

        float memW = w * memorizedCount / total;
        float learnW = w * learningCount / total;

        if (learnW > 0) {
            paint.setColor(ContextCompat.getColor(getContext(), R.color.status_learning));
            rect.set(0f, 0f, Math.min(w, memW + learnW), h);
            canvas.drawRoundRect(rect, r, r, paint);
        }
        if (memW > 0) {
            paint.setColor(ContextCompat.getColor(getContext(), R.color.indigo_500));
            rect.set(0f, 0f, memW, h);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
