package com.lexilearn.app.domain;

import org.junit.Test;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class ReviewScheduleTest {
    @Test public void ratingsHaveExpectedStatusAndDueIntervals() {
        long now = 1_767_225_600_000L; // 2026-01-01T00:00:00Z
        assertEquals("new", ReviewSchedule.status("forgot"));
        assertEquals("learning", ReviewSchedule.status("hard"));
        assertEquals("memorized", ReviewSchedule.status("remembered"));
        assertEquals("2026-01-01T00:00:00.000Z", ReviewSchedule.utcTimestamp(now));
        assertEquals("2026-01-02T00:00:00.000Z", ReviewSchedule.utcTimestamp(ReviewSchedule.nextReviewMillis("forgot", now)));
        assertEquals("2026-01-04T00:00:00.000Z", ReviewSchedule.utcTimestamp(ReviewSchedule.nextReviewMillis("hard", now)));
        assertEquals("2026-01-08T00:00:00.000Z", ReviewSchedule.utcTimestamp(ReviewSchedule.nextReviewMillis("remembered", now)));
    }

    @Test public void studyDateUsesDeviceLocalTimezone() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            assertEquals("2026-01-02", ReviewSchedule.localStudyDate(1_767_308_400_000L));
        } finally { TimeZone.setDefault(original); }
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsUnknownRating() {
        ReviewSchedule.days("unknown");
    }

    @Test public void rememberedStreakDoublesIntervalUpToCap() {
        assertEquals(1, ReviewSchedule.intervalDays("forgot", 1, 3, 7, 5));
        assertEquals(3, ReviewSchedule.intervalDays("hard", 1, 3, 7, 5));
        assertEquals(7, ReviewSchedule.intervalDays("remembered", 1, 3, 7, 0));
        assertEquals(14, ReviewSchedule.intervalDays("remembered", 1, 3, 7, 1));
        assertEquals(28, ReviewSchedule.intervalDays("remembered", 1, 3, 7, 2));
        assertEquals(ReviewSchedule.MAX_INTERVAL_DAYS, ReviewSchedule.intervalDays("remembered", 1, 3, 30, 50));
    }

    @Test public void streakGrowsOnlyOnRemembered() {
        assertEquals(3, ReviewSchedule.nextStreak("remembered", 2));
        assertEquals(0, ReviewSchedule.nextStreak("hard", 2));
        assertEquals(0, ReviewSchedule.nextStreak("forgot", 2));
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsBaseIntervalOutsideProfileRange() {
        ReviewSchedule.intervalDays("hard", 1, 31, 7, 0);
    }

    @Test public void endOfLocalDayIsLastMillisecondOfDeviceDay() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            long now = 1_767_225_600_000L; // 2026-01-01 07:00 in Vietnam
            assertEquals("2026-01-01T16:59:59.999Z", ReviewSchedule.utcTimestamp(ReviewSchedule.endOfLocalDayMillis(now)));
        } finally { TimeZone.setDefault(original); }
    }

    @Test public void customIntervalIsApplied() {
        long now = 1_767_225_600_000L;
        assertEquals("2026-01-06T00:00:00.000Z", ReviewSchedule.utcTimestamp(
                ReviewSchedule.nextReviewMillis(now, 5)));
    }
}
