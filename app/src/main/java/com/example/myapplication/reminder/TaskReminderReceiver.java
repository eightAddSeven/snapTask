package com.example.myapplication.reminder;

import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.db.AppDatabaseHelper;
import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.notification.NotificationDelivery;
import com.example.myapplication.notification.NotificationStore;

/** Records each delivered deadline reminder and posts it to the system when permitted. */
public final class TaskReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "deadline_reminders";

    @Override
    @SuppressLint("MissingPermission") // NotificationDelivery.canPost checks it before posting.
    public void onReceive(Context context, Intent intent) {
        long taskId = TaskReminderScheduler.taskId(intent);
        long deadlineMillis = TaskReminderScheduler.deadlineMillis(intent);
        if (taskId <= 0L || deadlineMillis <= 0L) return;
        TaskEntity task;
        try (AppDatabaseHelper database = new AppDatabaseHelper(context)) {
            task = database.getTaskById(taskId);
        }
        long now = System.currentTimeMillis();
        if (task == null || task.isDeleted() || TaskReminderScheduler.isCompleted(task)
                || TaskDeadlineParser.parse(task.getEndTime(), deadlineMillis) != deadlineMillis) return;
        String activeOwner = NotificationStore.currentOwner();
        String owner = NotificationStore.ownerOrLocal(task.getUserId());
        if (owner.isEmpty()) owner = activeOwner;
        boolean active = owner.equals(activeOwner);

        if (TaskReminderScheduler.ACTION_SNOOZE.equals(intent.getAction())) {
            if (!active) return;
            TaskReminderScheduler.scheduleSnooze(
                    context,
                    taskId,
                    TaskReminderScheduler.taskTitle(intent),
                    TaskReminderScheduler.deadlineText(intent),
                    deadlineMillis
            );
            NotificationManagerCompat.from(context).cancel(notificationId(taskId));
            return;
        }
        int reminderOffset = TaskReminderScheduler.reminderOffset(intent);
        String title = task.getTitle();
        if (title == null || title.trim().isEmpty()) title = "未命名待办";
        String deadline = task.getDisplayTime();
        if (deadline == null || deadline.trim().isEmpty()) deadline = "即将截止";
        String detail = title + " · " + deadline;
        String reminderTitle = now >= deadlineMillis ? "待办已到截止时间"
                : buildReminderTitle(reminderOffset);
        String id = "deadline:" + taskId + ":" + deadlineMillis + ":" + reminderOffset;
        if (reminderOffset < 0) id += ":" + TaskReminderScheduler.triggerAt(intent);
        boolean added = NotificationStore.get(context).addMessage(owner, new NotificationStore.Message(
                id, NotificationStore.DEADLINE, reminderTitle, detail, now, false));
        if (reminderOffset >= 0) {
            TaskReminderScheduler.markDelivered(context, taskId, deadlineMillis, reminderOffset);
        }
        if (!added || !active || !NotificationDelivery.canPost(context)) return;
        createChannel(context);

        Intent snoozeIntent = new Intent(context, TaskReminderReceiver.class)
                .setAction(TaskReminderScheduler.ACTION_SNOOZE)
                .putExtras(intent);
        PendingIntent snoozeAction = PendingIntent.getBroadcast(
                context,
                notificationId(taskId) + 100_000,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(reminderTitle)
                .setContentText(detail)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(detail))
                .setColor(ContextCompat.getColor(context, R.color.accent_lime))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(NotificationDelivery.openMessage(context, id))
                .addAction(R.drawable.ic_clock_small_line, "15 分钟后提醒", snoozeAction);

        NotificationManagerCompat.from(context).notify(
                notificationId(taskId),
                notification.build()
        );
    }

    private void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "待办截止提醒",
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("按待办事项设置的提醒时间发送通知");
        manager.createNotificationChannel(channel);
    }

    private String buildReminderTitle(int offsetMinutes) {
        if (offsetMinutes < 0) return "稍后提醒：待办即将截止";
        if (offsetMinutes >= 1440 && offsetMinutes % 1440 == 0) {
            return "待办将在 " + (offsetMinutes / 1440) + " 天内截止";
        }
        if (offsetMinutes >= 60 && offsetMinutes % 60 == 0) {
            return "待办将在 " + (offsetMinutes / 60) + " 小时内截止";
        }
        return "待办将在 " + offsetMinutes + " 分钟内截止";
    }

    private static int notificationId(long taskId) {
        return (int) (taskId ^ (taskId >>> 32));
    }
}
