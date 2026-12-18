package com.lexilearn.app.domain;

import com.lexilearn.app.model.QuizAttempt;
import org.junit.Test;
import static org.junit.Assert.*;

public class QuizDurationTest {
    @Test public void durationUsesUtcAcrossMidnight() {
        QuizAttempt attempt = new QuizAttempt(1, "Du lịch", QuizGenerator.EN_VI, 3, 2,
                "2026-12-12T23:59:30.250Z", "2026-12-13T00:01:05.750Z");
        assertEquals(95500, attempt.durationMillis);
        assertEquals("01:35", QuizDuration.format(attempt.durationMillis));
    }

    @Test public void displayHandlesShortAndLongAttempts() {
        assertEquals("00:00", QuizDuration.format(999));
        assertEquals("00:09", QuizDuration.format(9000));
        assertEquals("59:59", QuizDuration.format(3599999));
        assertEquals("1:00:00", QuizDuration.format(3600000));
        assertEquals("25:02:03", QuizDuration.format(90123000));
    }

    @Test public void invalidLegacyTimestampsDoNotInventADuration() {
        String valid = "2026-12-12T10:00:00.000Z";
        for (String value : new String[]{null, "", "old", "2026-02-30T00:00:00.000Z", valid + "extra"}) {
            assertEquals(-1, QuizDuration.between(value, valid));
            assertEquals(-1, QuizDuration.between(valid, value));
        }
        assertEquals(-1, QuizDuration.between(valid, "2026-12-12T09:00:00.000Z"));
        assertEquals("--:--", QuizDuration.format(-1));
    }
}
