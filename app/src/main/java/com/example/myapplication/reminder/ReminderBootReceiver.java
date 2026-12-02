package com.example.myapplication.reminder;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.myapplication.data.db.AppDatabaseHelper;
import com.example.myapplication.data.repository.TaskRepository;
import com.example.myapplication.notification.PersonalAlarmReceiver;

/** Restores alarms cleared by a device reboot or an application package replacement. */
public final class ReminderBootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
            if (PersonalAlarmReceiver.canScheduleExactly(context)) PersonalAlarmReceiver.restore(context);
            return;
        }
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        AppDatabaseHelper database = new AppDatabaseHelper(context);
        String activeUser = context.getSharedPreferences(TaskRepository.ACCOUNT_PREFS, Context.MODE_PRIVATE)
                .getString(TaskRepository.ACTIVE_USER_ID, "");
        new TaskReminderScheduler(context).syncAll(
                activeUser == null || activeUser.isEmpty()
                        ? database.getAllTasks()
                        : database.getAllTasks(activeUser)
        );
        database.close();
        PersonalAlarmReceiver.restore(context);
    }
}
