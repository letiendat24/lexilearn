package com.lexilearn.app.domain;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Spaced-repetition rule (a plain rule, not AI):
 * <ul>
 *   <li>FORGOT: review again after the profile's forgot interval (default 1 day); the streak resets.</li>
 *   <li>HARD: review again after the profile's hard interval (default 3 days); the streak resets.</li>
 *   <li>REMEMBERED: the profile's remembered interval (default 7 days), doubled for every earlier
 *       consecutive REMEMBERED rating of the same word (7 → 14 → 28 → ...), capped at
 *       {@link #MAX_INTERVAL_DAYS}.</li>
 * </ul>
 * A word counts as due for "today" when its next review falls on or before the end of the local day.
 */
public final class ReviewSchedule {
    public static final String FORGOT = "forgot", HARD = "hard", REMEMBERED = "remembered";
    /** Bounds of the per-profile base intervals a learner can configure. */
    public static final int MIN_BASE_DAYS = 1, MAX_BASE_DAYS = 30;
    /** Upper bound of a computed interval after streak growth. */
    public static final int MAX_INTERVAL_DAYS = 180;

    private ReviewSchedule() { }

    public static int days(String rating) {
        if (FORGOT.equals(rating)) return 1;
        if (HARD.equals(rating)) return 3;
        if (REMEMBERED.equals(rating)) return 7;
        throw new IllegalArgumentException("invalid_rating");
    }

    public static String status(String rating) {
        if (FORGOT.equals(rating)) return "new";
        if (HARD.equals(rating)) return "learning";
        if (REMEMBERED.equals(rating)) return "memorized";
        throw new IllegalArgumentException("invalid_rating");
    }

    /**
     * Interval in days for a rating.
     *
     * @param rememberedStreak how many REMEMBERED ratings this word received in a row just before this one
     */
    public static int intervalDays(String rating, int forgotDays, int hardDays, int rememberedDays, int rememberedStreak) {
        checkBase(forgotDays); checkBase(hardDays); checkBase(rememberedDays);
        if (rememberedStreak < 0) throw new IllegalArgumentException("invalid_streak");
        if (FORGOT.equals(rating)) return forgotDays;
        if (HARD.equals(rating)) return hardDays;
        if (!REMEMBERED.equals(rating)) throw new IllegalArgumentException("invalid_rating");
        long interval = rememberedDays;
        for (int i = 0; i < rememberedStreak && interval < MAX_INTERVAL_DAYS; i++) interval *= 2;
        return (int) Math.min(interval, MAX_INTERVAL_DAYS);
    }

    /** Streak after applying a rating: REMEMBERED extends it, anything else resets it. */
    public static int nextStreak(String rating, int rememberedStreak) {
        status(rating);
        return REMEMBERED.equals(rating) ? rememberedStreak + 1 : 0;
    }

    public static long nextReviewMillis(String rating, long nowMillis) {
        return nextReviewMillis(nowMillis, days(rating));
    }

    public static long nextReviewMillis(long nowMillis, int intervalDays) {
        if (intervalDays < 1 || intervalDays > MAX_INTERVAL_DAYS) throw new IllegalArgumentException("invalid_interval");
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        calendar.setTimeInMillis(nowMillis);
        calendar.add(Calendar.DAY_OF_YEAR, intervalDays);
        return calendar.getTimeInMillis();
    }

    /** Last millisecond of the device-local day containing {@code nowMillis}: the cutoff for "due today". */
    public static long endOfLocalDayMillis(long nowMillis) {
        Calendar calendar = Calendar.getInstance(TimeZone.getDefault(), Locale.US);
        calendar.setTimeInMillis(nowMillis);
        calendar.set(Calendar.HOUR_OF_DAY, 23);
        calendar.set(Calendar.MINUTE, 59);
        calendar.set(Calendar.SECOND, 59);
        calendar.set(Calendar.MILLISECOND, 999);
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

    private static void checkBase(int days) {
        if (days < MIN_BASE_DAYS || days > MAX_BASE_DAYS) throw new IllegalArgumentException("invalid_interval");
    }
}
