package com.example.myapplication;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.myapplication.util.TaskDateMatcher;

import org.junit.Test;

import java.util.Calendar;

public class TaskDateMatcherTest {

    private final Calendar today = createDate(2026, Calendar.OCTOBER, 28);

    @Test
    public void matchesSupportedExplicitDateFormats() {
        assertTrue(TaskDateMatcher.matches("2026年10月28日 下午3:00", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("10月28日 17:00", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("2026-10-28 17:00", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("2026/10/28", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("28.10.2026", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("10/28", 2026, Calendar.OCTOBER, 28, today));
    }

    @Test
    public void timeOnlyAndTodayKeywordsBelongOnlyToToday() {
        assertTrue(TaskDateMatcher.matches("17:00-18:10", 2026, Calendar.OCTOBER, 28, today));
        assertTrue(TaskDateMatcher.matches("今天下午3:00", 2026, Calendar.OCTOBER, 28, today));
        assertFalse(TaskDateMatcher.matches("17:00-18:10", 2026, Calendar.OCTOBER, 29, today));
    }

    @Test
    public void explicitOtherDateDoesNotMatch() {
        assertFalse(TaskDateMatcher.matches("2026年10月27日 17:00", 2026, Calendar.OCTOBER, 28, today));
    }

    @Test
    public void deadlineEndpointIsPlacedOnItsEndDate() {
        assertTrue(TaskDateMatcher.matches(
                "2026-10-31 18:00",
                2026,
                Calendar.OCTOBER,
                31,
                today
        ));
        assertFalse(TaskDateMatcher.matches(
                "2026-10-31 18:00",
                2026,
                Calendar.OCTOBER,
                28,
                today
        ));
    }

    private Calendar createDate(int year, int month, int day) {
        Calendar value = Calendar.getInstance();
        value.clear();
        value.set(year, month, day);
        return value;
    }
}
