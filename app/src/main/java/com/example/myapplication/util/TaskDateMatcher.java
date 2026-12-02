package com.example.myapplication.util;

import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared deadline-to-calendar matching rules used by calendar and profile screens. */
public final class TaskDateMatcher {

    private TaskDateMatcher() {}

    public static boolean matches(String deadline,
                                  int year,
                                  int zeroBasedMonth,
                                  int day,
                                  Calendar today) {
        if (deadline == null || deadline.trim().isEmpty()) {
            return isSameDay(today, year, zeroBasedMonth, day);
        }

        String value = deadline.trim();
        if (value.contains("今天") || value.contains("今日")) {
            return isSameDay(today, year, zeroBasedMonth, day);
        }

        Matcher chineseDate = Pattern.compile(
                "(?:(20\\d{2})年)?\\s*(\\d{1,2})月\\s*(\\d{1,2})日"
        ).matcher(value);
        if (chineseDate.find()) {
            int parsedYear = chineseDate.group(1) == null ? year : Integer.parseInt(chineseDate.group(1));
            return parsedYear == year
                    && Integer.parseInt(chineseDate.group(2)) - 1 == zeroBasedMonth
                    && Integer.parseInt(chineseDate.group(3)) == day;
        }

        Matcher fullDate = Pattern.compile(
                "(?<!\\d)(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})(?!\\d)"
        ).matcher(value);
        if (fullDate.find()) {
            return Integer.parseInt(fullDate.group(1)) == year
                    && Integer.parseInt(fullDate.group(2)) - 1 == zeroBasedMonth
                    && Integer.parseInt(fullDate.group(3)) == day;
        }

        Matcher dottedDate = Pattern.compile(
                "(?<!\\d)(\\d{1,2})\\.(\\d{1,2})\\.(20\\d{2})(?!\\d)"
        ).matcher(value);
        if (dottedDate.find()) {
            return Integer.parseInt(dottedDate.group(3)) == year
                    && Integer.parseInt(dottedDate.group(2)) - 1 == zeroBasedMonth
                    && Integer.parseInt(dottedDate.group(1)) == day;
        }

        Matcher shortDate = Pattern.compile(
                "(?<!\\d)(\\d{1,2})/(\\d{1,2})(?!\\d)"
        ).matcher(value);
        if (shortDate.find()) {
            return Integer.parseInt(shortDate.group(1)) - 1 == zeroBasedMonth
                    && Integer.parseInt(shortDate.group(2)) == day;
        }

        // A time-only or unstructured deadline is treated as today's task.
        return isSameDay(today, year, zeroBasedMonth, day);
    }

    private static boolean isSameDay(Calendar calendar, int year, int month, int day) {
        return calendar.get(Calendar.YEAR) == year
                && calendar.get(Calendar.MONTH) == month
                && calendar.get(Calendar.DAY_OF_MONTH) == day;
    }
}
