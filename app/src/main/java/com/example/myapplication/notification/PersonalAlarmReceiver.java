package com.example.myapplication.notification;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.myapplication.R;

import java.util.UUID;

public final class PersonalAlarmReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "personal_alarms";

    public static boolean canScheduleExactly(Context context) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        return manager != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || manager.canScheduleExactAlarms());
    }

    public static void create(Context context, String owner, String title, long triggerAt) {
        NotificationStore.Alarm alarm = new NotificationStore.Alarm(
                "alarm:" + UUID.randomUUID(), owner, title, triggerAt);
        NotificationStore.get(context).addAlarm(alarm);
        schedule(context, alarm);
    }

    public static void cancel(Context context, String owner, String id) {
        if (!NotificationStore.get(context).cancelAlarm(owner, id)) return;
        PendingIntent pending = pendingIntent(context, id, PendingIntent.FLAG_NO_CREATE);
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (pending != null) {
            if (manager != null) manager.cancel(pending);
            pending.cancel();
        }
    }

    public static void restore(Context context) {
        for (NotificationStore.Alarm alarm : NotificationStore.get(context).alarms(null)) {
            if (alarm.triggerAt <= System.currentTimeMillis()) deliver(context, alarm.id);
            else schedule(context, alarm);
        }
    }

    private static void schedule(Context context, NotificationStore.Alarm alarm) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (manager == null) return;
        PendingIntent pending = pendingIntent(context, alarm.id, PendingIntent.FLAG_UPDATE_CURRENT);
        if (canScheduleExactly(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAt, pending);
                return;
            } catch (SecurityException ignored) {
                // The user can revoke exact-alarm access between the check and this call.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAt, pending);
    }

    private static PendingIntent pendingIntent(Context context, String id, int flag) {
        Intent intent = new Intent(context, PersonalAlarmReceiver.class)
                .setData(new Uri.Builder().scheme("snaptask").authority("alarm").appendPath(id).build());
        return PendingIntent.getBroadcast(context, 0, intent, flag | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        Uri data = intent.getData();
        if (data != null && data.getLastPathSegment() != null) deliver(context, data.getLastPathSegment());
    }

    @SuppressLint("MissingPermission") // canPost checks the runtime permission and system setting.
    private static void deliver(Context context, String id) {
        String body = context.getString(R.string.inbox_alarm_due);
        NotificationStore.Alarm alarm = NotificationStore.get(context)
                .deliverAlarm(id, System.currentTimeMillis(), body);
        if (alarm == null || !alarm.owner.equals(NotificationStore.currentOwner())
                || !NotificationDelivery.canPost(context)) return;

        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    context.getString(R.string.inbox_alarm_type), NotificationManager.IMPORTANCE_HIGH);
            channel.setSound(sound, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(alarm.title)
                .setContentText(body)
                .setSound(sound)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(NotificationDelivery.openMessage(context, id));
        NotificationManagerCompat.from(context).notify(id, 0, notification.build());
    }
}
