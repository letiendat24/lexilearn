package com.lexilearn.app.domain;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Elapsed quiz time, including attempts saved before duration was shown in the UI. */
public final class QuizDuration {
    private QuizDuration() { }

    /** Returns -1 for legacy records whose timestamps cannot describe a duration. */
    public static long between(String startedAt, String completedAt) {
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        utc.setLenient(false);
        Date started = parse(utc, startedAt), completed = parse(utc, completedAt);
        if (started == null || completed == null || completed.before(started)) return -1;
        return completed.getTime() - started.getTime();
    }

    public static String format(long millis) {
        if (millis < 0) return "--:--";
        long seconds = millis / 1000;
        if (seconds >= 3600)
            return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    private static Date parse(SimpleDateFormat format, String value) {
        if (value == null) return null;
        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(value, position);
        return position.getIndex() == value.length() ? parsed : null;
    }
}
