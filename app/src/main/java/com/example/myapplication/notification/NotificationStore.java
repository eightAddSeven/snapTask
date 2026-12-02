package com.example.myapplication.notification;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

/** Device-local inbox and pending alarms, partitioned by the active account. */
public final class NotificationStore extends SQLiteOpenHelper {
    public static final String DEADLINE = "deadline";
    public static final String ALARM = "alarm";
    public static final String ANNOUNCEMENT = "announcement";

    private static NotificationStore instance;
    private final List<Runnable> listeners = new ArrayList<>();

    public static synchronized NotificationStore get(Context context) {
        if (instance == null) instance = new NotificationStore(context.getApplicationContext());
        return instance;
    }

    public static String currentOwner() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? "" : user.getUid();
    }

    public static String ownerOrLocal(String owner) {
        return owner == null ? "" : owner;
    }

    private NotificationStore(Context context) {
        super(context, "snaptask_notifications.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE messages (owner TEXT NOT NULL, id TEXT NOT NULL, "
                + "kind TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, "
                + "received_at INTEGER NOT NULL, is_read INTEGER NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (owner, id))");
        db.execSQL("CREATE INDEX messages_by_time ON messages (owner, received_at DESC)");
        db.execSQL("CREATE INDEX unread_messages ON messages (owner) WHERE is_read = 0");
        db.execSQL("CREATE TABLE alarms (id TEXT PRIMARY KEY NOT NULL, owner TEXT NOT NULL, "
                + "title TEXT NOT NULL, trigger_at INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // The initial schema has no migrations.
    }

    public void addListener(Runnable listener) { listeners.add(listener); }
    public void removeListener(Runnable listener) { listeners.remove(listener); }

    private void notifyChanged() {
        for (Runnable listener : new ArrayList<>(listeners)) listener.run();
    }

    public void claimLocal(String owner) {
        if (owner.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("owner", owner);
        db.beginTransaction();
        try {
            db.updateWithOnConflict("messages", values, "owner = ''", null, SQLiteDatabase.CONFLICT_IGNORE);
            db.delete("messages", "owner = ''", null);
            db.update("alarms", values, "owner = ''", null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public boolean addMessage(String owner, Message message) {
        boolean added = insertMessage(getWritableDatabase(), owner, message);
        if (added) notifyChanged();
        return added;
    }

    public void addMessages(String owner, List<Message> messages) {
        if (messages.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        boolean changed = false;
        db.beginTransaction();
        try {
            for (Message message : messages) changed |= insertMessage(db, owner, message);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        if (changed) notifyChanged();
    }

    private boolean insertMessage(SQLiteDatabase db, String owner, Message message) {
        ContentValues values = new ContentValues();
        values.put("owner", owner);
        values.put("id", message.id);
        values.put("kind", message.kind);
        values.put("title", message.title);
        values.put("body", message.body);
        values.put("received_at", message.receivedAt);
        return db.insertWithOnConflict("messages", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1;
    }

    public boolean hasUnread(String owner) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT 1 FROM messages WHERE owner = ? AND is_read = 0 LIMIT 1", new String[]{owner})) {
            return cursor.moveToFirst();
        }
    }

    public List<Message> messages(String owner) {
        List<Message> messages = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, kind, title, body, received_at, is_read FROM messages "
                        + "WHERE owner = ? ORDER BY received_at DESC, id DESC", new String[]{owner})) {
            while (cursor.moveToNext()) {
                messages.add(new Message(cursor.getString(0), cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), cursor.getLong(4), cursor.getInt(5) != 0));
            }
        }
        return messages;
    }

    public void markRead(String owner, String id) {
        ContentValues values = new ContentValues();
        values.put("is_read", 1);
        String filter = "owner = ? AND is_read = 0";
        String[] args = {owner};
        if (id != null) {
            filter += " AND id = ?";
            args = new String[]{owner, id};
        }
        if (getWritableDatabase().update("messages", values, filter, args) != 0) notifyChanged();
    }

    void addAlarm(Alarm alarm) {
        ContentValues values = new ContentValues();
        values.put("owner", alarm.owner);
        values.put("id", alarm.id);
        values.put("title", alarm.title);
        values.put("trigger_at", alarm.triggerAt);
        getWritableDatabase().insertOrThrow("alarms", null, values);
        notifyChanged();
    }

    public List<Alarm> alarms(String owner) {
        List<Alarm> alarms = new ArrayList<>();
        String filter = owner == null ? "" : " WHERE owner = ?";
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id, owner, title, trigger_at FROM alarms" + filter + " ORDER BY trigger_at",
                owner == null ? null : new String[]{owner})) {
            while (cursor.moveToNext()) alarms.add(readAlarm(cursor));
        }
        return alarms;
    }

    boolean cancelAlarm(String owner, String id) {
        boolean removed = getWritableDatabase().delete("alarms", "owner = ? AND id = ?",
                new String[]{owner, id}) != 0;
        if (removed) notifyChanged();
        return removed;
    }

    Alarm deliverAlarm(String id, long now, String body) {
        SQLiteDatabase db = getWritableDatabase();
        Alarm alarm;
        db.beginTransaction();
        try (Cursor cursor = db.rawQuery(
                "SELECT id, owner, title, trigger_at FROM alarms WHERE id = ?", new String[]{id})) {
            if (!cursor.moveToFirst()) return null;
            alarm = readAlarm(cursor);
            if (alarm.triggerAt > now) return null;
            insertMessage(db, alarm.owner, new Message(alarm.id, ALARM, alarm.title, body, now, false));
            db.delete("alarms", "id = ?", new String[]{id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        notifyChanged();
        return alarm;
    }

    private static Alarm readAlarm(Cursor cursor) {
        return new Alarm(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3));
    }

    public static final class Message {
        public final String id, kind, title, body;
        public final long receivedAt;
        public final boolean read;

        public Message(String id, String kind, String title, String body, long receivedAt, boolean read) {
            this.id = id;
            this.kind = kind;
            this.title = title;
            this.body = body;
            this.receivedAt = receivedAt;
            this.read = read;
        }
    }

    public static final class Alarm {
        public final String id, owner, title;
        public final long triggerAt;

        Alarm(String id, String owner, String title, long triggerAt) {
            this.id = id;
            this.owner = owner;
            this.title = title;
            this.triggerAt = triggerAt;
        }
    }
}
