package com.lexilearn.app.domain;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.assertEquals;

public class StudyStatisticsTest {
    @Test public void streakIncludesTodayAndDistinctDays() {
        assertEquals(3, StudyStatistics.streak(Arrays.asList("2026-11-25", "2026-11-24",
                "2026-11-24", "2026-11-23", "2026-11-20"), "2026-11-25"));
    }

    @Test public void streakAllowsYesterdayBeforeTodaysStudy() {
        assertEquals(2, StudyStatistics.streak(Arrays.asList("2026-11-24", "2026-11-23"), "2026-11-25"));
    }

    @Test public void streakStopsAtGap() {
        assertEquals(0, StudyStatistics.streak(Collections.singletonList("2026-11-22"), "2026-11-25"));
    }
}
