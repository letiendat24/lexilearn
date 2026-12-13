package com.lexilearn.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.core.content.ContextCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.ui.common.BarChartView;
import com.lexilearn.app.ui.common.DonutChartView;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DashboardChartInstrumentedTest {
    @Test public void shortOrMissingWeeklyDataClearsPreviousBars() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            BarChartView view = new BarChartView(context);
            view.setData(new int[]{9, 8, 7, 6, 5, 4, 3}, null, 10);
            view.setData(new int[]{-3, 2}, new String[]{null, ""}, 0);
            String description = view.getContentDescription().toString();
            assertTrue(description.contains(context.getString(R.string.chart_day_description, context.getString(R.string.day_mon), 0)));
            assertTrue(description.contains(context.getString(R.string.chart_day_description, context.getString(R.string.day_wed), 0)));
            Bitmap shortData = draw(view, 700, 350);
            shortData.recycle();
            view.setData(null, null, 10);
            Bitmap empty = draw(view, 700, 350);
            assertEquals(0, countColor(empty, ContextCompat.getColor(context, R.color.indigo_500)));
            assertEquals(0, countColor(empty, ContextCompat.getColor(context, R.color.indigo_100)));
            empty.recycle();
        });
    }

    @Test public void donutKeepsSmallSegmentsProportionalAndAvoidsTotalOverflow() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            DonutChartView view = new DonutChartView(context);
            view.setCounts(1, 0, 999);
            Bitmap smallSegment = draw(view, 600, 600);
            int memorizedPixels = countColor(smallSegment, ContextCompat.getColor(context, R.color.indigo_500));
            int freshPixels = countColor(smallSegment, ContextCompat.getColor(context, R.color.indigo_100));
            assertTrue("A small segment must stay below 0.3% of the ring", memorizedPixels < freshPixels * 0.003);
            smallSegment.recycle();
            view.setCounts(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
            assertEquals(context.getString(R.string.chart_memory_description, 6_442_450_941L,
                    Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE), view.getContentDescription().toString());
            Bitmap hugeTotal = draw(view, 300, 300);
            hugeTotal.recycle();
            view.setCounts(-1, -2, -3);
            Bitmap empty = draw(view, 300, 300);
            assertTrue(countColor(empty, ContextCompat.getColor(context, R.color.divider)) > 0);
            empty.recycle();
        });
    }

    @Test public void chartsRespectAsymmetricPadding() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            DonutChartView donut = new DonutChartView(context);
            donut.setCounts(3, 2, 1);
            donut.setPadding(80, 40, 20, 60);
            Bitmap image = draw(donut, 400, 400);
            assertEquals(0, image.getPixel(50, 200));
            assertEquals(0, image.getPixel(200, 350));
            image.recycle();
            BarChartView bar = new BarChartView(context);
            bar.setPadding(80, 40, 20, 60);
            bar.setData(new int[]{1, 2, 3, 4, 5, 6, 7}, null, 5);
            image = draw(bar, 700, 350);
            assertEquals(0, image.getPixel(40, 160));
            assertEquals(0, image.getPixel(350, 330));
            image.recycle();
        });
    }

    private static Bitmap draw(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image));
        return image;
    }

    private static int countColor(Bitmap image, int color) {
        int[] pixels = new int[image.getWidth() * image.getHeight()];
        image.getPixels(pixels, 0, image.getWidth(), 0, 0, image.getWidth(), image.getHeight());
        int count = 0;
        for (int pixel : pixels) if (pixel == color) count++;
        return count;
    }
}
