package com.example.myapplication.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.example.myapplication.data.entity.TaskEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Schedules every user-selected reminder offset and supports notification snoozing. */
public final class TaskReminderScheduler {

    public static final String ACTION_SNOOZE = "com.example.myapplication.action.SNOOZE_REMINDER";
    public static final long SNOOZE_MILLIS = 15L * 60L * 1000L;
    private static final String PREFS_NAME = "task_reminder_state";
    private static final String EXTRA_TASK_ID = "task_id";
    private static final String EXTRA_TASK_TITLE = "task_title";
    private static final String EXTRA_DEADLINE_TEXT = "deadline_text";
    private static final String EXTRA_DEADLINE_MILLIS = "deadline_millis";
    private static final String EXTRA_REMINDER_OFFSET = "reminder_offset";
    private static final String EXTRA_TRIGGER_AT = "trigger_at";
    private static final String DELIVERED_PREFIX = "delivered_deadline_";
    private static final String SCHEDULED_PREFIX = "scheduled_offsets_";

    private final Context context;
    private final AlarmManager alarmManager;
    private final SharedPreferences preferences;

    public TaskReminderScheduler(Context context) {
        this.context = context.getApplicationContext();
        this.alarmManager = (AlarmManager) this.context.getSystemService(Context.ALARM_SERVICE);
        this.preferences = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void sync(TaskEntity task) {
        if (task == null || task.getId() <= 0L) return;
        boolean inactive = isCompleted(task) || task.isDeleted();
        cancelScheduledAlarms(task.getId(), inactive);
        if (inactive) return;

        long now = System.currentTimeMillis();
        long deadlineMillis = TaskDeadlineParser.parse(task.getEndTime(), now);
        if (deadlineMillis <= now) return;

        List<Integer> offsets = parseOffsets(task.getReminderOffsets());
        Collections.sort(offsets, Collections.reverseOrder());
        List<Integer> scheduled = new ArrayList<>();
        boolean immediateScheduled = false;
        for (int offsetMinutes : offsets) {
            if (preferences.getBoolean(deliveredKey(task.getId(), deadlineMillis, offsetMinutes), false)) {
                continue;
            }
            long reminderAt = deadlineMillis - offsetMinutes * 60_000L;
            if (reminderAt <= now) {
                if (immediateScheduled) continue;
                reminderAt = now + 1_500L;
                immediateScheduled = true;
            }
            schedule(task.getId(), task.getTitle(), task.getDisplayTime(), deadlineMillis,
                    offsetMinutes, reminderAt);
            scheduled.add(offsetMinutes);
        }
        preferences.edit().putString(scheduledKey(task.getId()), joinOffsets(scheduled)).apply();
    }

    public void syncAll(List<TaskEntity> tasks) {
        if (tasks == null) return;
        for (TaskEntity task : tasks) sync(task);
    }

    public void cancel(long taskId, boolean clearDeliveryHistory) {
        cancelScheduledAlarms(taskId, true);
        if (clearDeliveryHistory) clearDeliveryHistory(taskId);
    }

    public static void scheduleSnooze(Context context,
                                      long taskId,
                                      String title,
                                      String deadlineText,
                                      long deadlineMillis) {
        TaskReminderScheduler scheduler = new TaskReminderScheduler(context);
        scheduler.schedule(taskId, title, deadlineText, deadlineMillis, -15,
                System.currentTimeMillis() + SNOOZE_MILLIS);
    }

    private void schedule(long taskId,
                          String title,
                          String deadlineText,
                          long deadlineMillis,
                          int offsetMinutes,
                          long triggerAt) {
        if (alarmManager == null) return;
        PendingIntent pendingIntent = buildPendingIntent(taskId, title, deadlineText,
                deadlineMillis, offsetMinutes, triggerAt);
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
    }

    private void cancelScheduledAlarms(long taskId, boolean includeSnooze) {
        List<Integer> offsets = parseOffsets(preferences.getString(scheduledKey(taskId), "1440,60,15"));
        if (includeSnooze && !offsets.contains(-15)) offsets.add(-15);
        for (int offset : offsets) {
            if (offset < 0 && !includeSnooze) continue;
            Intent intent = new Intent(context, TaskReminderReceiver.class);
            PendingIntent existing = PendingIntent.getBroadcast(
                    context,
                    requestCode(taskId, offset),
                    intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );
            if (existing != null && alarmManager != null) {
                alarmManager.cancel(existing);
                existing.cancel();
            }
        }
        preferences.edit().remove(scheduledKey(taskId)).apply();
    }

    private PendingIntent buildPendingIntent(long taskId,
                                             String title,
                                             String deadlineText,
                                             long deadlineMillis,
                                             int offsetMinutes,
                                             long triggerAt) {
        Intent intent = new Intent(context, TaskReminderReceiver.class)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_TASK_TITLE, title)
                .putExtra(EXTRA_DEADLINE_TEXT, deadlineText)
                .putExtra(EXTRA_DEADLINE_MILLIS, deadlineMillis)
                .putExtra(EXTRA_REMINDER_OFFSET, offsetMinutes)
                .putExtra(EXTRA_TRIGGER_AT, triggerAt);
        return PendingIntent.getBroadcast(
                context,
                requestCode(taskId, offsetMinutes),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    static void markDelivered(Context context, long taskId, long deadlineMillis, int offsetMinutes) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(deliveredKey(taskId, deadlineMillis, offsetMinutes), true)
                .apply();
    }

    static String taskTitle(Intent intent) { return intent.getStringExtra(EXTRA_TASK_TITLE); }
    static String deadlineText(Intent intent) { return intent.getStringExtra(EXTRA_DEADLINE_TEXT); }
    static long taskId(Intent intent) { return intent.getLongExtra(EXTRA_TASK_ID, -1L); }
    static long deadlineMillis(Intent intent) { return intent.getLongExtra(EXTRA_DEADLINE_MILLIS, -1L); }
    static int reminderOffset(Intent intent) { return intent.getIntExtra(EXTRA_REMINDER_OFFSET, 1440); }
    static long triggerAt(Intent intent) { return intent.getLongExtra(EXTRA_TRIGGER_AT, 0L); }

    private static List<Integer> parseOffsets(String value) {
        List<Integer> result = new ArrayList<>();
        if (value != null) {
            for (String part : value.split(",")) {
                try {
                    int offset = Integer.parseInt(part.trim());
                    if (!result.contains(offset)) result.add(offset);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed legacy values.
                }
            }
        }
        if (result.isEmpty()) result.add(1440);
        return result;
    }

    private static String joinOffsets(List<Integer> offsets) {
        StringBuilder builder = new StringBuilder();
        for (int offset : offsets) {
            if (builder.length() > 0) builder.append(',');
            builder.append(offset);
        }
        return builder.toString();
    }

    private void clearDeliveryHistory(long taskId) {
        SharedPreferences.Editor editor = preferences.edit();
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith(DELIVERED_PREFIX + taskId + "_")) editor.remove(key);
        }
        editor.apply();
    }

    static boolean isCompleted(TaskEntity task) {
        String status = task.getStatus();
        if (status == null) return false;
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return normalized.contains("COMPLETED") || status.contains("已完成");
    }

    private static String deliveredKey(long taskId, long deadlineMillis, int offsetMinutes) {
        return DELIVERED_PREFIX + taskId + "_" + deadlineMillis + "_" + offsetMinutes;
    }

    private static String scheduledKey(long taskId) {
        return SCHEDULED_PREFIX + taskId;
    }

    private static int requestCode(long taskId, int offsetMinutes) {
        long mixed = taskId * 31L + offsetMinutes * 17L;
        return (int) (mixed ^ (mixed >>> 32));
    }
}
