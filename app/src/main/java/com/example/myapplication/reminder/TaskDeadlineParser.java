package com.example.myapplication.reminder;

import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts the task endpoint formats used by OCR, AI and manual editing into a timestamp. */
public final class TaskDeadlineParser {

    private static final Pattern FULL_DATE = Pattern.compile(
            "(?<!\\d)(20\\d{2})\\s*(?:年\\s*|[-/.])\\s*(\\d{1,2})\\s*(?:月\\s*|[-/.])\\s*(\\d{1,2})(?:日)?"
    );
    private static final Pattern SHORT_DATE = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日?"
    );
    private static final Pattern CLOCK_TIME = Pattern.compile(
            "(?i)(?<!\\d)(\\d{1,2})(?:[:：.](\\d{2})|点(?:(\\d{1,2})分?)?)(?!\\d)"
    );

    private TaskDeadlineParser() {
    }

    public static long parse(String value, long nowMillis) {
        if (value == null || value.trim().isEmpty()) return -1L;
        String text = value.trim();

        DateParts date = findLastFullDate(text);
        if (date == null) date = findLastShortDate(text, nowMillis);
        if (date == null && (text.contains("今天") || text.contains("今日"))) {
            Calendar today = Calendar.getInstance();
            today.setTimeInMillis(nowMillis);
            date = new DateParts(
                    today.get(Calendar.YEAR),
                    today.get(Calendar.MONTH) + 1,
                    today.get(Calendar.DAY_OF_MONTH),
                    0
            );
        }

        if (date == null) return parseTimeOnlyToday(text, nowMillis);

        ClockParts clock = findLastClock(text.substring(date.matchStart));
        int hour = clock == null ? 23 : clock.hour;
        int minute = clock == null ? 59 : clock.minute;
        return buildMillis(date.year, date.month, date.day, hour, minute);
    }

    private static DateParts findLastFullDate(String text) {
        Matcher matcher = FULL_DATE.matcher(text);
        DateParts result = null;
        while (matcher.find()) {
            result = new DateParts(
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3)),
                    matcher.start()
            );
        }
        return result;
    }

    private static DateParts findLastShortDate(String text, long nowMillis) {
        Matcher matcher = SHORT_DATE.matcher(text);
        DateParts result = null;
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);
        while (matcher.find()) {
            result = new DateParts(
                    now.get(Calendar.YEAR),
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    matcher.start()
            );
        }
        return result;
    }

    private static long parseTimeOnlyToday(String text, long nowMillis) {
        ClockParts clock = findLastClock(text);
        if (clock == null) return -1L;
        Calendar today = Calendar.getInstance();
        today.setTimeInMillis(nowMillis);
        return buildMillis(
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH) + 1,
                today.get(Calendar.DAY_OF_MONTH),
                clock.hour,
                clock.minute
        );
    }

    private static ClockParts findLastClock(String text) {
        Matcher matcher = CLOCK_TIME.matcher(text);
        ClockParts result = null;
        while (matcher.find()) {
            int hour = Integer.parseInt(matcher.group(1));
            String minuteGroup = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            int minute = minuteGroup == null ? 0 : Integer.parseInt(minuteGroup);
            String marker = text.substring(Math.max(0, matcher.start() - 4), matcher.start())
                    .toLowerCase();
            if ((marker.contains("下午") || marker.contains("晚上") || marker.contains("pm"))
                    && hour < 12) {
                hour += 12;
            } else if ((marker.contains("上午") || marker.contains("凌晨") || marker.contains("am"))
                    && hour == 12) {
                hour = 0;
            } else if (marker.contains("中午") && hour < 11) {
                hour += 12;
            }
            if (hour <= 23 && minute <= 59) result = new ClockParts(hour, minute);
        }
        return result;
    }

    private static long buildMillis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.setLenient(false);
        calendar.set(year, month - 1, day, hour, minute, 0);
        try {
            return calendar.getTimeInMillis();
        } catch (IllegalArgumentException ignored) {
            return -1L;
        }
    }

    private static final class DateParts {
        final int year;
        final int month;
        final int day;
        final int matchStart;

        DateParts(int year, int month, int day, int matchStart) {
            this.year = year;
            this.month = month;
            this.day = day;
            this.matchStart = matchStart;
        }
    }

    private static final class ClockParts {
        final int hour;
        final int minute;

        ClockParts(int hour, int minute) {
            this.hour = hour;
            this.minute = minute;
        }
    }
}
