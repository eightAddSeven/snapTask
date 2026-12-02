package com.example.myapplication.notification;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.myapplication.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public final class NotificationInboxActivity extends AppCompatActivity {
    static final String EXTRA_MESSAGE_ID = "inbox_message_id";

    private final Runnable storeListener = this::refresh;
    private final ActivityResultLauncher<String> requestNotificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), ignored -> refresh());
    private NotificationStore store;
    private AnnouncementSync announcementSync;
    private MessageAdapter adapter;
    private LinearLayout pendingAlarms;
    private View empty, markAll;
    private AlertDialog activeDialog;
    private String displayedOwner;
    private String requestedId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_notification_inbox);
        View root = findViewById(R.id.inboxRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
        store = NotificationStore.get(this);
        announcementSync = new AnnouncementSync(this, this::refresh);

        findViewById(R.id.inboxBack).setOnClickListener(v -> finish());
        findViewById(R.id.inboxAddAlarm).setOnClickListener(v -> showAlarmEditor());
        ListView list = findViewById(R.id.inboxList);
        View header = getLayoutInflater().inflate(R.layout.view_notification_inbox_header, list, false);
        list.addHeaderView(header, null, false);
        pendingAlarms = header.findViewById(R.id.inboxPendingAlarms);
        empty = header.findViewById(R.id.inboxEmpty);
        markAll = header.findViewById(R.id.inboxMarkAll);
        markAll.setOnClickListener(v -> store.markRead(NotificationStore.currentOwner(), null));
        adapter = new MessageAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof NotificationStore.Message) openMessage((NotificationStore.Message) item);
        });
        if (savedInstanceState == null) requestedId = getIntent().getStringExtra(EXTRA_MESSAGE_ID);
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.addListener(storeListener);
        announcementSync.start();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onStop() {
        store.removeListener(storeListener);
        announcementSync.stop();
        super.onStop();
    }

    private void refresh() {
        String owner = NotificationStore.currentOwner();
        if (displayedOwner != null && !displayedOwner.equals(owner) && activeDialog != null) {
            activeDialog.dismiss();
        }
        displayedOwner = owner;
        adapter.messages = store.messages(owner);
        adapter.notifyDataSetChanged();
        empty.setVisibility(adapter.messages.isEmpty() ? View.VISIBLE : View.GONE);
        markAll.setVisibility(store.hasUnread(owner) ? View.VISIBLE : View.INVISIBLE);
        renderPendingAlarms(owner);
        if (requestedId == null) return;
        for (NotificationStore.Message message : adapter.messages) {
            if (requestedId.equals(message.id)) {
                requestedId = null;
                openMessage(message);
                break;
            }
        }
    }

    private void renderPendingAlarms(String owner) {
        pendingAlarms.removeAllViews();
        List<NotificationStore.Alarm> alarms = store.alarms(owner);
        for (NotificationStore.Alarm alarm : alarms) {
            View row = getLayoutInflater().inflate(R.layout.item_inbox_message, pendingAlarms, false);
            bindRow(row, NotificationStore.ALARM, alarm.title, getString(R.string.inbox_alarm_pending),
                    alarm.triggerAt, false);
            row.setForeground(getDrawable(android.R.drawable.list_selector_background));
            row.setFocusable(true);
            row.setOnClickListener(v -> showDialog(dialog()
                    .setTitle(alarm.title)
                    .setMessage(getString(R.string.inbox_alarm_scheduled_for, displayDateTime(alarm.triggerAt)))
                    .setNegativeButton(R.string.inbox_keep, null)
                    .setPositiveButton(R.string.inbox_remove_alarm,
                            (d, which) -> PersonalAlarmReceiver.cancel(this, owner, alarm.id)).create()));
            pendingAlarms.addView(row);
        }
        if (!alarms.isEmpty() && !PersonalAlarmReceiver.canScheduleExactly(this)) {
            MaterialButton settings = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            settings.setText(R.string.inbox_alarm_exact_settings);
            settings.setTextColor(ContextCompat.getColor(this, R.color.text_dark));
            settings.setOnClickListener(v -> openAlarmSettings());
            pendingAlarms.addView(settings);
        }
    }

    private void openAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", getPackageName(), null)));
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, R.string.inbox_alarm_inexact_hint, Toast.LENGTH_LONG).show();
        }
    }

    private void openMessage(NotificationStore.Message message) {
        showDialog(dialog().setTitle(message.title)
                .setMessage(messageMeta(message.kind, message.receivedAt) + "\n\n" + message.body)
                .setPositiveButton(R.string.inbox_done, null).create());
        store.markRead(NotificationStore.currentOwner(), message.id);
    }

    private MaterialAlertDialogBuilder dialog() {
        return new MaterialAlertDialogBuilder(this);
    }

    private void showDialog(AlertDialog dialog) {
        activeDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (activeDialog == dialog) activeDialog = null;
        });
        dialog.show();
    }

    private void showAlarmEditor() {
        View form = getLayoutInflater().inflate(R.layout.dialog_create_alarm, null);
        EditText title = form.findViewById(R.id.alarmTitle);
        TextView date = form.findViewById(R.id.alarmDate);
        TextView time = form.findViewById(R.id.alarmTime);
        form.findViewById(R.id.alarmTimingNote).setVisibility(PersonalAlarmReceiver.canScheduleExactly(this)
                ? View.GONE : View.VISIBLE);

        Calendar due = Calendar.getInstance();
        due.add(Calendar.MINUTE, 5);
        due.set(Calendar.SECOND, 0);
        due.set(Calendar.MILLISECOND, 0);
        Runnable showDateTime = () -> {
            date.setText(DateFormat.getMediumDateFormat(this).format(due.getTime()));
            time.setText(DateFormat.getTimeFormat(this).format(due.getTime()));
        };
        showDateTime.run();
        date.setOnClickListener(v -> {
            DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
                due.set(year, month, day);
                showDateTime.run();
            }, due.get(Calendar.YEAR), due.get(Calendar.MONTH), due.get(Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMinDate(System.currentTimeMillis());
            picker.show();
        });
        time.setOnClickListener(v -> new TimePickerDialog(this, (view, hour, minute) -> {
            due.set(Calendar.HOUR_OF_DAY, hour);
            due.set(Calendar.MINUTE, minute);
            showDateTime.run();
        }, due.get(Calendar.HOUR_OF_DAY), due.get(Calendar.MINUTE), DateFormat.is24HourFormat(this)).show());

        AlertDialog editor = dialog().setTitle(R.string.inbox_add_alarm).setView(form)
                .setNegativeButton(R.string.inbox_cancel, null)
                .setPositiveButton(R.string.inbox_save_alarm, null).create();
        showDialog(editor);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = title.getText().toString().trim();
            if (text.isEmpty()) {
                title.setError(getString(R.string.inbox_alarm_empty_title));
                return;
            }
            if (due.getTimeInMillis() <= System.currentTimeMillis()) {
                Toast.makeText(this, R.string.inbox_alarm_future, Toast.LENGTH_SHORT).show();
                return;
            }
            PersonalAlarmReceiver.create(this, NotificationStore.currentOwner(), text, due.getTimeInMillis());
            editor.dismiss();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });
    }

    private String displayDateTime(long millis) {
        Date date = new Date(millis);
        return DateFormat.getMediumDateFormat(this).format(date) + " " + DateFormat.getTimeFormat(this).format(date);
    }

    private String messageMeta(String kind, long time) {
        int label = R.string.inbox_announcement_type;
        if (NotificationStore.DEADLINE.equals(kind)) label = R.string.inbox_deadline_type;
        if (NotificationStore.ALARM.equals(kind)) label = R.string.inbox_alarm_type;
        return getString(R.string.inbox_message_meta, getString(label), displayDateTime(time));
    }

    private void bindRow(View row, String kind, String title, String body, long time, boolean unread) {
        ImageView icon = row.findViewById(R.id.inboxItemIcon);
        int glyph = R.drawable.ic_info_line;
        int accent = R.color.home_card_lavender;
        if (NotificationStore.DEADLINE.equals(kind)) {
            glyph = R.drawable.ic_nav_calendar;
            accent = R.color.home_card_lime;
        } else if (NotificationStore.ALARM.equals(kind)) {
            glyph = R.drawable.ic_clock_small_line;
            accent = R.color.home_card_sage;
        }
        icon.setImageResource(glyph);
        icon.setBackgroundTintList(ContextCompat.getColorStateList(this, accent));
        TextView meta = row.findViewById(R.id.inboxItemMeta);
        meta.setText(messageMeta(kind, time));
        meta.setContentDescription(unread ? getString(R.string.inbox_unread_accessibility, meta.getText()) : null);
        ((TextView) row.findViewById(R.id.inboxItemTitle)).setText(title);
        ((TextView) row.findViewById(R.id.inboxItemBody)).setText(body);
        row.findViewById(R.id.inboxItemUnread).setVisibility(unread ? View.VISIBLE : View.INVISIBLE);
    }

    private final class MessageAdapter extends BaseAdapter {
        private List<NotificationStore.Message> messages = Collections.emptyList();

        @Override public int getCount() { return messages.size(); }
        @Override public NotificationStore.Message getItem(int position) { return messages.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            View row = recycled == null
                    ? getLayoutInflater().inflate(R.layout.item_inbox_message, parent, false) : recycled;
            NotificationStore.Message message = getItem(position);
            bindRow(row, message.kind, message.title, message.body, message.receivedAt, !message.read);
            return row;
        }
    }
}
