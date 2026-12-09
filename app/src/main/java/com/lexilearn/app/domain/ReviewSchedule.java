package com.lexilearn.app.domain;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Simple review rule: forgot 1 day, hard 3 days, remembered 7 days. */
public final class ReviewSchedule {
    private ReviewSchedule() { }

    public static int days(String rating) {
        if ("forgot".equals(rating)) return 1;
        if ("hard".equals(rating)) return 3;
        if ("remembered".equals(rating)) return 7;
        throw new IllegalArgumentException("invalid_rating");
    }

    public static String status(String rating) {
        if ("forgot".equals(rating)) return "new";
        if ("hard".equals(rating)) return "learning";
        if ("remembered".equals(rating)) return "memorized";
        throw new IllegalArgumentException("invalid_rating");
    }

    public static long nextReviewMillis(String rating, long nowMillis) {
        return nextReviewMillis(nowMillis, days(rating));
    }

    public static long nextReviewMillis(long nowMillis, int intervalDays) {
        if (intervalDays < 1 || intervalDays > 30) throw new IllegalArgumentException("invalid_interval");
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        calendar.setTimeInMillis(nowMillis);
        calendar.add(Calendar.DAY_OF_YEAR, intervalDays);
        return calendar.getTimeInMillis();
    }

    public static String utcTimestamp(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(millis));
    }

    public static String localStudyDate(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return format.format(new Date(millis));
    }
}
