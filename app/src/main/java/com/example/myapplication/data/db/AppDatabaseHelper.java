package com.example.myapplication.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.data.entity.UserProfileEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AppDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "actionizer.db";
    private static final int DATABASE_VERSION = 9;

    public AppDatabaseHelper(Context context) {
        this(context, DATABASE_NAME);
    }

    AppDatabaseHelper(Context context, String databaseName) {
        super(context, databaseName, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. Source Materials Table
        db.execSQL("CREATE TABLE source_material (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "type TEXT, " +
                "content_or_path TEXT, " +
                "import_timestamp INTEGER)");

        // 2. Tasks Table
        db.execSQL("CREATE TABLE tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "uuid TEXT, " +
                "user_id TEXT, " +
                "title TEXT, " +
                "detail_content TEXT, " +
                "owner TEXT, " +
                "deadline TEXT, " +
                "time_type TEXT, " +
                "start_time TEXT, " +
                "end_time TEXT, " +
                "display_time TEXT, " +
                "location TEXT, " +
                "submission_method TEXT, " +
                "requirements TEXT, " +
                "execution_conditions TEXT, " +
                "status TEXT, " +
                "priority TEXT, " +
                "is_ai_inferred INTEGER, " +
                "evidence_snippet TEXT, " +
                "source_material_id INTEGER, " +
                "project_name TEXT, " +
                "tags TEXT, " +
                "repeat_rule TEXT, " +
                "next_occurrence_created INTEGER, " +
                "reminder_offsets TEXT, " +
                "event_confidence REAL, " +
                "time_confidence REAL, " +
                "location_confidence REAL, " +
                "estimated_duration_minutes INTEGER DEFAULT 60, " +
                "difficulty TEXT DEFAULT 'medium', " +
                "recommended_start_time TEXT, " +
                "recommended_end_time TEXT, " +
                "schedule_status TEXT DEFAULT 'unscheduled', " +
                "schedule_reason TEXT, " +
                "submission_email TEXT, " +
                "auto_scheduled INTEGER DEFAULT 1, " +
                "updated_at INTEGER, " +
                "is_deleted INTEGER DEFAULT 0, " +
                "sync_state TEXT)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_tasks_uuid ON tasks(uuid)");

        // 3. SubTasks Table
        db.execSQL("CREATE TABLE sub_tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "task_id INTEGER, " +
                "title TEXT, " +
                "is_completed INTEGER)");

        // 4. Task Change Logs Table
        db.execSQL("CREATE TABLE task_change_logs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "task_id INTEGER, " +
                "old_deadline TEXT, " +
                "new_deadline TEXT, " +
                "change_description TEXT, " +
                "change_time INTEGER)");

        // 5. User Profile Table
        db.execSQL("CREATE TABLE user_profiles (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id TEXT, " +
                "username TEXT, " +
                "current_role TEXT, " +
                "avatar_data TEXT, " +
                "updated_at INTEGER)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_user_profiles_user_id " +
                "ON user_profiles(user_id)");

        // A profile is created only after Firebase establishes a guest or registered identity.
        // Keeping this table empty prevents a demo nickname from appearing as a real account.
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 5) {
            addColumnIfMissing(db, "tasks", "time_type", "TEXT");
            addColumnIfMissing(db, "tasks", "start_time", "TEXT");
            addColumnIfMissing(db, "tasks", "end_time", "TEXT");
            addColumnIfMissing(db, "tasks", "display_time", "TEXT");
            db.execSQL("UPDATE tasks SET time_type = " +
                    "CASE WHEN deadline IS NULL OR TRIM(deadline) = '' THEN 'unknown' ELSE 'legacy' END " +
                    "WHERE time_type IS NULL");
            db.execSQL("UPDATE tasks SET end_time = deadline WHERE end_time IS NULL");
            db.execSQL("UPDATE tasks SET display_time = deadline WHERE display_time IS NULL");
        }
        if (oldVersion < 6) {
            addColumnIfMissing(db, "tasks", "uuid", "TEXT");
            addColumnIfMissing(db, "tasks", "user_id", "TEXT");
            addColumnIfMissing(db, "tasks", "project_name", "TEXT");
            addColumnIfMissing(db, "tasks", "tags", "TEXT");
            addColumnIfMissing(db, "tasks", "repeat_rule", "TEXT");
            addColumnIfMissing(db, "tasks", "reminder_offsets", "TEXT");
            addColumnIfMissing(db, "tasks", "event_confidence", "REAL");
            addColumnIfMissing(db, "tasks", "time_confidence", "REAL");
            addColumnIfMissing(db, "tasks", "location_confidence", "REAL");
            addColumnIfMissing(db, "tasks", "updated_at", "INTEGER");
            addColumnIfMissing(db, "tasks", "is_deleted", "INTEGER DEFAULT 0");
            addColumnIfMissing(db, "tasks", "sync_state", "TEXT");
            db.execSQL("UPDATE tasks SET repeat_rule='none' WHERE repeat_rule IS NULL");
            db.execSQL("UPDATE tasks SET reminder_offsets='1440' WHERE reminder_offsets IS NULL");
            db.execSQL("UPDATE tasks SET updated_at=" + System.currentTimeMillis() + " WHERE updated_at IS NULL");
            db.execSQL("UPDATE tasks SET is_deleted=0 WHERE is_deleted IS NULL");
            db.execSQL("UPDATE tasks SET sync_state='PENDING' WHERE sync_state IS NULL");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_tasks_uuid ON tasks(uuid)");
        }
        if (oldVersion < 7) {
            addColumnIfMissing(db, "user_profiles", "user_id", "TEXT");
            addColumnIfMissing(db, "user_profiles", "avatar_data", "TEXT");
            addColumnIfMissing(db, "user_profiles", "updated_at", "INTEGER");
            db.execSQL("UPDATE user_profiles SET updated_at=" + System.currentTimeMillis()
                    + " WHERE updated_at IS NULL");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_user_profiles_user_id " +
                    "ON user_profiles(user_id)");
        }
        if (oldVersion < 8) {
            addColumnIfMissing(db, "tasks", "estimated_duration_minutes", "INTEGER DEFAULT 60");
            addColumnIfMissing(db, "tasks", "difficulty", "TEXT DEFAULT 'medium'");
            addColumnIfMissing(db, "tasks", "recommended_start_time", "TEXT");
            addColumnIfMissing(db, "tasks", "recommended_end_time", "TEXT");
            addColumnIfMissing(db, "tasks", "schedule_status", "TEXT DEFAULT 'unscheduled'");
            addColumnIfMissing(db, "tasks", "schedule_reason", "TEXT");
            addColumnIfMissing(db, "tasks", "submission_email", "TEXT");
            addColumnIfMissing(db, "tasks", "auto_scheduled", "INTEGER DEFAULT 1");
            db.execSQL("UPDATE tasks SET estimated_duration_minutes=60 " +
                    "WHERE estimated_duration_minutes IS NULL OR estimated_duration_minutes <= 0");
            db.execSQL("UPDATE tasks SET difficulty='medium' WHERE difficulty IS NULL");
            db.execSQL("UPDATE tasks SET schedule_status='unscheduled' WHERE schedule_status IS NULL");
            db.execSQL("UPDATE tasks SET auto_scheduled=1 WHERE auto_scheduled IS NULL");
        }
        if (oldVersion < 9) {
            addColumnIfMissing(db, "tasks", "next_occurrence_created", "INTEGER");
        }
    }

    private void addColumnIfMissing(SQLiteDatabase db, String table, String column, String type) {
        if (!hasColumn(db, table, column)) {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        }
    }

    private boolean hasColumn(SQLiteDatabase db, String table, String column) {
        Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            int nameIndex = cursor.getColumnIndex("name");
            while (cursor.moveToNext()) {
                if (nameIndex >= 0 && column.equalsIgnoreCase(cursor.getString(nameIndex))) return true;
            }
            return false;
        } finally {
            cursor.close();
        }
    }

    // Task CRUD
    public long insertTask(TaskEntity task) {
        SQLiteDatabase db = getWritableDatabase();
        ensureLocalMetadata(task);
        return db.insertWithOnConflict("tasks", null, toValues(task), SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void updateTask(TaskEntity task) {
        SQLiteDatabase db = getWritableDatabase();
        ensureLocalMetadata(task);
        db.update("tasks", toValues(task), "id = ?", new String[]{String.valueOf(task.getId())});
    }

    public void saveTaskCompletion(TaskEntity task, TaskEntity nextOccurrence) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            updateTask(task);
            if (nextOccurrence != null) {
                ensureLocalMetadata(nextOccurrence);
                if (getTaskByUuid(nextOccurrence.getUuid()) == null) {
                    nextOccurrence.setId(db.insertOrThrow("tasks", null, toValues(nextOccurrence)));
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void markTaskDeleted(long taskId, long updatedAt) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("is_deleted", 1);
        values.put("updated_at", updatedAt);
        values.put("sync_state", TaskEntity.SYNC_PENDING);
        db.update("tasks", values, "id = ?", new String[]{String.valueOf(taskId)});
    }

    public void deleteTaskPermanently(String uuid) {
        if (uuid == null || uuid.trim().isEmpty()) return;
        getWritableDatabase().delete("tasks", "uuid = ?", new String[]{uuid});
    }

    public List<TaskEntity> getAllTasks() {
        return queryTasks("is_deleted = 0", null);
    }

    public List<TaskEntity> getAllTasks(String userId) {
        if (userId == null || userId.trim().isEmpty()) return getAllTasks();
        return queryTasks("is_deleted = 0 AND (user_id = ? OR user_id IS NULL OR user_id = '')", new String[]{userId});
    }

    public List<TaskEntity> getTasksNeedingSync(String userId) {
        return queryTasks("(user_id = ? OR user_id IS NULL OR user_id = '') AND sync_state != ?",
                new String[]{userId, TaskEntity.SYNC_SYNCED});
    }

    private List<TaskEntity> queryTasks(String selection, String[] args) {
        List<TaskEntity> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query("tasks", null, selection, args, null, null, "id DESC");
        if (cursor.moveToFirst()) {
            do {
                TaskEntity task = fromCursor(cursor);
                if (task.getUuid() == null || task.getUuid().trim().isEmpty()) {
                    task.setUuid(UUID.randomUUID().toString());
                    task.setSyncState(TaskEntity.SYNC_PENDING);
                    updateTask(task);
                }
                list.add(task);
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    public TaskEntity getTaskById(long taskId) {
        Cursor cursor = getReadableDatabase().query("tasks", null, "id = ?",
                new String[]{String.valueOf(taskId)}, null, null, null, "1");
        try {
            return cursor.moveToFirst() ? fromCursor(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    public TaskEntity getTaskByUuid(String uuid) {
        if (uuid == null || uuid.trim().isEmpty()) return null;
        Cursor cursor = getReadableDatabase().query("tasks", null, "uuid = ?",
                new String[]{uuid}, null, null, null, "1");
        try {
            return cursor.moveToFirst() ? fromCursor(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    public void upsertRemoteTask(TaskEntity remote, String userId) {
        if (remote == null || remote.getUuid() == null || remote.getUuid().trim().isEmpty()) return;
        TaskEntity local = getTaskByUuid(remote.getUuid());
        if (local != null && !TaskEntity.SYNC_SYNCED.equals(local.getSyncState())
                && local.getUpdatedAt() > remote.getUpdatedAt()) {
            return;
        }
        remote.setUserId(userId);
        remote.setSyncState(TaskEntity.SYNC_SYNCED);
        if (local == null) {
            remote.setId(0L);
            insertTask(remote);
        } else {
            remote.setId(local.getId());
            updateTask(remote);
        }
    }

    public void markSyncState(String uuid, String state) {
        ContentValues values = new ContentValues();
        values.put("sync_state", state);
        getWritableDatabase().update("tasks", values, "uuid = ?", new String[]{uuid});
    }

    public void assignUnownedTasks(String userId) {
        if (userId == null || userId.trim().isEmpty()) return;
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("sync_state", TaskEntity.SYNC_PENDING);
        getWritableDatabase().update("tasks", values,
                "user_id IS NULL OR user_id = ''", null);
    }

    public void reassignTasks(String fromUserId, String toUserId) {
        if (fromUserId == null || fromUserId.trim().isEmpty()
                || toUserId == null || toUserId.trim().isEmpty()) return;
        ContentValues values = new ContentValues();
        values.put("user_id", toUserId);
        values.put("sync_state", TaskEntity.SYNC_PENDING);
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update("tasks", values, "user_id = ?", new String[]{fromUserId});
    }

    private void ensureLocalMetadata(TaskEntity task) {
        if (task.getUuid() == null || task.getUuid().trim().isEmpty()) {
            task.setUuid(UUID.randomUUID().toString());
        }
        if (task.getUpdatedAt() <= 0L) task.setUpdatedAt(System.currentTimeMillis());
        if (task.getSyncState() == null || task.getSyncState().trim().isEmpty()) {
            task.setSyncState(TaskEntity.SYNC_PENDING);
        }
    }

    private ContentValues toValues(TaskEntity task) {
        ContentValues cv = new ContentValues();
        cv.put("uuid", task.getUuid());
        cv.put("user_id", task.getUserId());
        cv.put("title", task.getTitle());
        cv.put("detail_content", task.getDetailContent());
        cv.put("owner", task.getOwner());
        cv.put("deadline", task.getDeadline());
        cv.put("time_type", task.getTimeType());
        cv.put("start_time", task.getStartTime());
        cv.put("end_time", task.getEndTime());
        cv.put("display_time", task.getDisplayTime());
        cv.put("location", task.getLocation());
        cv.put("submission_method", task.getSubmissionMethod());
        cv.put("requirements", task.getRequirements());
        cv.put("execution_conditions", task.getExecutionConditions());
        cv.put("status", task.getStatus());
        cv.put("priority", task.getPriority());
        cv.put("is_ai_inferred", task.isAiInferred() ? 1 : 0);
        cv.put("evidence_snippet", task.getEvidenceSnippet());
        cv.put("source_material_id", task.getSourceMaterialId());
        cv.put("project_name", task.getProject());
        cv.put("tags", task.getTags());
        cv.put("repeat_rule", task.getRepeatRule());
        cv.put("next_occurrence_created", task.getNextOccurrenceCreated());
        cv.put("reminder_offsets", task.getReminderOffsets());
        cv.put("event_confidence", task.getEventConfidence());
        cv.put("time_confidence", task.getTimeConfidence());
        cv.put("location_confidence", task.getLocationConfidence());
        cv.put("estimated_duration_minutes", task.getEstimatedDurationMinutes());
        cv.put("difficulty", task.getDifficulty());
        cv.put("recommended_start_time", task.getRecommendedStartTime());
        cv.put("recommended_end_time", task.getRecommendedEndTime());
        cv.put("schedule_status", task.getScheduleStatus());
        cv.put("schedule_reason", task.getScheduleReason());
        cv.put("submission_email", task.getSubmissionEmail());
        cv.put("auto_scheduled", task.isAutoScheduled() ? 1 : 0);
        cv.put("updated_at", task.getUpdatedAt());
        cv.put("is_deleted", task.isDeleted() ? 1 : 0);
        cv.put("sync_state", task.getSyncState());
        return cv;
    }

    private TaskEntity fromCursor(Cursor cursor) {
        String priority = getNullableString(cursor, "priority");
        String location = getNullableString(cursor, "location");
        TaskEntity task = new TaskEntity(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                getNullableString(cursor, "title"),
                getNullableString(cursor, "detail_content"),
                getNullableString(cursor, "owner"),
                getNullableString(cursor, "deadline"),
                location == null ? "未指定地点" : location,
                getNullableString(cursor, "submission_method"),
                getNullableString(cursor, "requirements"),
                getNullableString(cursor, "execution_conditions"),
                getNullableString(cursor, "status"),
                priority == null ? "Medium Priority" : priority,
                getInt(cursor, "is_ai_inferred", 0) == 1,
                getNullableString(cursor, "evidence_snippet"),
                getLong(cursor, "source_material_id", 0L)
        );
        task.setUuid(getNullableString(cursor, "uuid"));
        task.setUserId(getNullableString(cursor, "user_id"));
        task.setTimeType(getNullableString(cursor, "time_type"));
        task.setStartTime(getNullableString(cursor, "start_time"));
        task.setEndTime(getNullableString(cursor, "end_time"));
        task.setDisplayTime(getNullableString(cursor, "display_time"));
        task.setProject(getNullableString(cursor, "project_name"));
        task.setTags(getNullableString(cursor, "tags"));
        task.setRepeatRule(getNullableString(cursor, "repeat_rule"));
        int nextOccurrenceCreated = getInt(cursor, "next_occurrence_created", -1);
        if (nextOccurrenceCreated >= 0) task.setNextOccurrenceCreated(nextOccurrenceCreated == 1);
        task.setReminderOffsets(getNullableString(cursor, "reminder_offsets"));
        task.setEventConfidence(getFloat(cursor, "event_confidence", 0f));
        task.setTimeConfidence(getFloat(cursor, "time_confidence", 0f));
        task.setLocationConfidence(getFloat(cursor, "location_confidence", 0f));
        task.setEstimatedDurationMinutes(getInt(cursor, "estimated_duration_minutes", 60));
        task.setDifficulty(getNullableString(cursor, "difficulty"));
        task.setRecommendedStartTime(getNullableString(cursor, "recommended_start_time"));
        task.setRecommendedEndTime(getNullableString(cursor, "recommended_end_time"));
        task.setScheduleStatus(getNullableString(cursor, "schedule_status"));
        task.setScheduleReason(getNullableString(cursor, "schedule_reason"));
        task.setSubmissionEmail(getNullableString(cursor, "submission_email"));
        task.setAutoScheduled(getInt(cursor, "auto_scheduled", 1) == 1);
        task.setUpdatedAt(getLong(cursor, "updated_at", 0L));
        task.setDeleted(getInt(cursor, "is_deleted", 0) == 1);
        task.setSyncState(getNullableString(cursor, "sync_state"));
        return task;
    }

    private String getNullableString(Cursor cursor, String column) {
        int index = cursor.getColumnIndex(column);
        return index >= 0 && !cursor.isNull(index) ? cursor.getString(index) : null;
    }

    private int getInt(Cursor cursor, String column, int fallback) {
        int index = cursor.getColumnIndex(column);
        return index >= 0 && !cursor.isNull(index) ? cursor.getInt(index) : fallback;
    }

    private long getLong(Cursor cursor, String column, long fallback) {
        int index = cursor.getColumnIndex(column);
        return index >= 0 && !cursor.isNull(index) ? cursor.getLong(index) : fallback;
    }

    private float getFloat(Cursor cursor, String column, float fallback) {
        int index = cursor.getColumnIndex(column);
        return index >= 0 && !cursor.isNull(index) ? cursor.getFloat(index) : fallback;
    }

    // User Profile
    public UserProfileEntity getUserProfile(String userId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor;
        if (userId == null || userId.trim().isEmpty()) {
            cursor = db.rawQuery(
                    "SELECT * FROM user_profiles WHERE user_id IS NULL ORDER BY id LIMIT 1",
                    null
            );
        } else {
            cursor = db.rawQuery(
                    "SELECT * FROM user_profiles WHERE user_id = ? ORDER BY id LIMIT 1",
                    new String[]{userId}
            );
        }
        UserProfileEntity profile = null;
        if (cursor.moveToFirst()) {
            profile = new UserProfileEntity(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    getNullableString(cursor, "user_id"),
                    getNullableString(cursor, "username"),
                    getNullableString(cursor, "current_role"),
                    getNullableString(cursor, "avatar_data"),
                    getLong(cursor, "updated_at", 0L)
            );
        }
        cursor.close();
        return profile;
    }

    public void assignUnownedUserProfile(String userId) {
        if (userId == null || userId.trim().isEmpty() || getUserProfile(userId) != null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        db.update("user_profiles", values,
                "id = (SELECT id FROM user_profiles WHERE user_id IS NULL ORDER BY id LIMIT 1)",
                null);
    }

    public void upsertUserProfile(UserProfileEntity profile) {
        if (profile == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        String userId = profile.getUserId();
        if (userId == null || userId.trim().isEmpty()) cv.putNull("user_id");
        else cv.put("user_id", userId);
        cv.put("username", profile.getUsername());
        cv.put("current_role", profile.getCurrentRole());
        cv.put("avatar_data", profile.getAvatarData());
        cv.put("updated_at", profile.getUpdatedAt());
        if (userId == null || userId.trim().isEmpty()) {
            int updated = db.update(
                    "user_profiles",
                    cv,
                    "id = (SELECT id FROM user_profiles WHERE user_id IS NULL ORDER BY id LIMIT 1)",
                    null
            );
            if (updated == 0) db.insert("user_profiles", null, cv);
            return;
        }
        db.insertWithOnConflict("user_profiles", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }
}
