package com.example.myapplication.scheduling;

import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.reminder.TaskDeadlineParser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic, offline scheduler. AI estimates task effort and difficulty; this class owns
 * conflict resolution so a new task, completion or postponement can re-plan every open task.
 */
public final class TaskSchedulingEngine {

    private static final long MINUTE = 60_000L;
    private static final int WORK_DAY_START_HOUR = 8;
    private static final int WORK_DAY_END_HOUR = 22;

    public boolean replan(List<TaskEntity> tasks, long nowMillis) {
        if (tasks == null || tasks.isEmpty()) return false;
        List<Window> occupied = new ArrayList<>();
        List<TaskEntity> flexible = new ArrayList<>();
        boolean changed = false;

        for (TaskEntity task : tasks) {
            if (task == null || task.isDeleted() || isCompleted(task)) continue;
            String type = task.getTimeType();
            if (TaskEntity.TIME_TYPE_RANGE.equals(type) || TaskEntity.TIME_TYPE_POINT.equals(type)) {
                long start = TaskDeadlineParser.parse(task.getStartTime(), nowMillis);
                long end = TaskDeadlineParser.parse(task.getEndTime(), nowMillis);
                if (start < 0L) start = end;
                if (end < 0L) end = start;
                if (start >= 0L && end >= 0L) {
                    if (end < start) end = start;
                    if (end == start) end += Math.max(15, task.getEstimatedDurationMinutes()) * MINUTE;
                    if (end > nowMillis) occupied.add(new Window(start, end));
                    String status = end <= nowMillis
                            ? TaskEntity.SCHEDULE_EXPIRED : TaskEntity.SCHEDULE_FIXED;
                    String reason = end <= nowMillis
                            ? "该固定时间任务已结束"
                            : "固定时间任务，不参与弹性移动";
                    changed |= apply(task, start, end, status, reason);
                    continue;
                }
            }
            if (task.isAutoScheduled()) flexible.add(task);
            else changed |= apply(task, -1L, -1L, TaskEntity.SCHEDULE_UNSCHEDULED,
                    "已关闭自动排程");
        }

        occupied.sort(Comparator.comparingLong(window -> window.start));
        flexible.sort((left, right) -> {
            int priority = Integer.compare(priorityWeight(right), priorityWeight(left));
            if (priority != 0) return priority;
            long leftDeadline = deadline(left, nowMillis);
            long rightDeadline = deadline(right, nowMillis);
            int due = Long.compare(normalizeDeadline(leftDeadline), normalizeDeadline(rightDeadline));
            if (due != 0) return due;
            int difficulty = Integer.compare(difficultyWeight(right), difficultyWeight(left));
            if (difficulty != 0) return difficulty;
            return Integer.compare(right.getEstimatedDurationMinutes(), left.getEstimatedDurationMinutes());
        });

        long cursor = roundUpQuarterHour(nowMillis);
        for (TaskEntity task : flexible) {
            long due = deadline(task, nowMillis);
            int duration = clamp(task.getEstimatedDurationMinutes(), 15, 12 * 60);
            if (due > 0L && due <= nowMillis) {
                changed |= apply(task, -1L, -1L, TaskEntity.SCHEDULE_EXPIRED,
                        "截止时间已过，请修改截止时间或标记完成");
                continue;
            }

            long start = findAvailable(cursor, duration, occupied);
            long end = start + duration * MINUTE;
            String status = TaskEntity.SCHEDULE_SCHEDULED;
            String reason = "已按优先级、截止时间与预计耗时自动安排";
            if (due > 0L && end > due) {
                status = TaskEntity.SCHEDULE_IMPOSSIBLE;
                reason = "按当前任务量预计无法在截止前完成，建议缩短耗时、延期或提高优先级";
            } else if (due > 0L) {
                long slack = due - end;
                if (slack < Math.max(60L * MINUTE, duration * MINUTE / 2L)) {
                    status = TaskEntity.SCHEDULE_AT_RISK;
                    reason = "可以按时完成，但剩余缓冲较少";
                }
            }
            changed |= apply(task, start, end, status, reason);
            occupied.add(new Window(start, end));
            occupied.sort(Comparator.comparingLong(window -> window.start));
            cursor = end;
        }
        return changed;
    }

    private static long findAvailable(long candidate, int durationMinutes, List<Window> occupied) {
        long start = moveIntoWorkingHours(candidate, durationMinutes);
        for (int guard = 0; guard < 512; guard++) {
            long end = start + durationMinutes * MINUTE;
            Window conflict = null;
            for (Window window : occupied) {
                if (window.end <= start) continue;
                if (window.start >= end) break;
                conflict = window;
                break;
            }
            if (conflict == null) return start;
            start = moveIntoWorkingHours(roundUpQuarterHour(conflict.end), durationMinutes);
        }
        return start;
    }

    private static long moveIntoWorkingHours(long value, int durationMinutes) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(value);
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        if (hour < WORK_DAY_START_HOUR) {
            calendar.set(Calendar.HOUR_OF_DAY, WORK_DAY_START_HOUR);
            calendar.set(Calendar.MINUTE, 0);
        } else {
            long endMinute = hour * 60L + minute + durationMinutes;
            if (hour >= WORK_DAY_END_HOUR || endMinute > WORK_DAY_END_HOUR * 60L) {
                calendar.add(Calendar.DAY_OF_MONTH, 1);
                calendar.set(Calendar.HOUR_OF_DAY, WORK_DAY_START_HOUR);
                calendar.set(Calendar.MINUTE, 0);
            }
        }
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    private static long deadline(TaskEntity task, long nowMillis) {
        if (!TaskEntity.TIME_TYPE_DEADLINE.equals(task.getTimeType())) return -1L;
        return TaskDeadlineParser.parse(task.getEndTime(), nowMillis);
    }

    private static long normalizeDeadline(long value) {
        return value > 0L ? value : Long.MAX_VALUE;
    }

    private static int priorityWeight(TaskEntity task) {
        String priority = task.getPriority().toLowerCase(Locale.ROOT);
        if (priority.contains("high") || priority.contains("高") || priority.contains("紧急")) return 3;
        if (priority.contains("low") || priority.contains("低")) return 1;
        return 2;
    }

    private static int difficultyWeight(TaskEntity task) {
        String difficulty = task.getDifficulty().toLowerCase(Locale.ROOT);
        if (difficulty.contains("hard") || difficulty.contains("高") || difficulty.contains("困难")) return 3;
        if (difficulty.contains("easy") || difficulty.contains("低") || difficulty.contains("简单")) return 1;
        return 2;
    }

    private static boolean apply(TaskEntity task, long start, long end, String status, String reason) {
        String startText = start > 0L ? format(start) : "";
        String endText = end > 0L ? format(end) : "";
        boolean changed = !startText.equals(task.getRecommendedStartTime())
                || !endText.equals(task.getRecommendedEndTime())
                || !status.equals(task.getScheduleStatus())
                || !reason.equals(task.getScheduleReason());
        task.setRecommendedStartTime(startText);
        task.setRecommendedEndTime(endText);
        task.setScheduleStatus(status);
        task.setScheduleReason(reason);
        return changed;
    }

    private static String format(long value) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(value);
    }

    private static long roundUpQuarterHour(long value) {
        long quarter = 15L * MINUTE;
        return ((value + quarter - 1L) / quarter) * quarter;
    }

    private static boolean isCompleted(TaskEntity task) {
        String status = task.getStatus();
        return status != null && (status.equalsIgnoreCase("COMPLETED")
                || status.contains("完成") || status.contains("已完成"));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Window {
        final long start;
        final long end;

        Window(long start, long end) {
            this.start = start;
            this.end = end;
        }
    }
}
