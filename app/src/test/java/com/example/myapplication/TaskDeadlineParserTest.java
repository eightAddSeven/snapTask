package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.myapplication.reminder.TaskDeadlineParser;

import org.junit.Test;

import java.util.Calendar;

public class TaskDeadlineParserTest {

    private final long now = time(2026, Calendar.OCTOBER, 29, 10, 0);

    @Test
    public void parsesNormalizedAiEndpoint() {
        assertEquals(
                time(2026, Calendar.OCTOBER, 31, 18, 0),
                TaskDeadlineParser.parse("2026-10-31 18:00", now)
        );
    }

    @Test
    public void usesLastTimeAsSameDayRangeEndpoint() {
        assertEquals(
                time(2026, Calendar.NOVEMBER, 29, 16, 30),
                TaskDeadlineParser.parse("2026-11-29(周日)(14:30-16:30)", now)
        );
    }

    @Test
    public void understandsChineseAfternoonTime() {
        assertEquals(
                time(2026, Calendar.OCTOBER, 30, 15, 0),
                TaskDeadlineParser.parse("2026年10月30日下午3：00", now)
        );
    }

    @Test
    public void invalidTextDoesNotScheduleReminder() {
        assertTrue(TaskDeadlineParser.parse("时间待定", now) < 0L);
    }

    private long time(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis();
    }
}
