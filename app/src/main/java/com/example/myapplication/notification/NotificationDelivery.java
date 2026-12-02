package com.example.myapplication.notification;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;
import androidx.core.content.ContextCompat;

public final class NotificationDelivery {
    private NotificationDelivery() { }

    public static boolean canPost(Context context) {
        return (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED)
                && NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    public static PendingIntent openMessage(Context context, String id) {
        Intent intent = new Intent(context, NotificationInboxActivity.class)
                .setData(new Uri.Builder().scheme("snaptask").authority("notification").appendPath(id).build())
                .putExtra(NotificationInboxActivity.EXTRA_MESSAGE_ID, id);
        return TaskStackBuilder.create(context).addNextIntentWithParentStack(intent)
                .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
