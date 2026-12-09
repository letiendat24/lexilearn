package com.lexilearn.app.domain;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/** Computes a streak from distinct local study dates. Yesterday still counts until today is studied. */
public final class StudyStatistics {
    private StudyStatistics() { }

    public static int streak(List<String> studyDates, String today) {
        Set<String> days = new HashSet<>(studyDates);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        Calendar cursor = Calendar.getInstance();
        try { cursor.setTime(format.parse(today)); }
        catch (ParseException exception) { throw new IllegalArgumentException("invalid_today", exception); }
        if (!days.contains(today)) cursor.add(Calendar.DAY_OF_YEAR, -1);
        int count = 0;
        while (days.contains(format.format(cursor.getTime()))) { count++; cursor.add(Calendar.DAY_OF_YEAR, -1); }
        return count;
    }
}
