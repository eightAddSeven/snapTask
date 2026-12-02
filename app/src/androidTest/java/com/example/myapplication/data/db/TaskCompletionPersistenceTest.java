package com.example.myapplication.data.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.myapplication.data.entity.TaskEntity;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(AndroidJUnit4.class)
public class TaskCompletionPersistenceTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final String databaseName = "task-completion-test-" + UUID.randomUUID() + ".db";

    @Test
    public void restoredStatusAndSuccessorSurviveReopeningDatabase() {
        try {
            long taskId;
            try (AppDatabaseHelper database = new AppDatabaseHelper(context, databaseName)) {
                TaskEntity task = new TaskEntity();
                task.setRepeatRule(TaskEntity.REPEAT_WEEKLY);
                task.setStatus(TaskEntity.STATUS_COMPLETED);
                task.setNextOccurrenceCreated(true);
                taskId = database.insertTask(task);
                task.setId(taskId);

                TaskEntity next = new TaskEntity();
                next.setUuid("next-occurrence");
                next.setStatus(TaskEntity.STATUS_TODO);
                next.setTitle("Existing next occurrence");
                database.saveTaskCompletion(task, next);

                task.setStatus(TaskEntity.STATUS_TODO);
                database.saveTaskCompletion(task, null);
            }
            try (AppDatabaseHelper database = new AppDatabaseHelper(context, databaseName)) {
                TaskEntity restored = database.getTaskById(taskId);
                assertEquals(TaskEntity.STATUS_TODO, restored.getStatus());
                assertEquals(Boolean.TRUE, restored.getNextOccurrenceCreated());

                restored.setStatus(TaskEntity.STATUS_COMPLETED);
                TaskEntity duplicate = new TaskEntity();
                duplicate.setUuid("next-occurrence");
                duplicate.setTitle("Duplicate");
                database.saveTaskCompletion(restored, duplicate);

                assertEquals(TaskEntity.STATUS_COMPLETED, database.getTaskById(taskId).getStatus());
                assertEquals(2, database.getAllTasks().size());
                assertEquals("Existing next occurrence", database.getTaskByUuid("next-occurrence").getTitle());
            }
        } finally {
            context.deleteDatabase(databaseName);
        }
    }

    @Test
    public void upgradeKeepsLegacyCompletedTasks() {
        try {
            try (SQLiteDatabase legacy = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)) {
                legacy.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY, status TEXT, repeat_rule TEXT)");
                legacy.execSQL("INSERT INTO tasks VALUES (1, 'COMPLETED', 'weekly')");
                legacy.setVersion(8);
            }
            try (AppDatabaseHelper database = new AppDatabaseHelper(context, databaseName)) {
                TaskEntity task = database.getTaskById(1);
                assertEquals(TaskEntity.STATUS_COMPLETED, task.getStatus());
                assertEquals(TaskEntity.REPEAT_WEEKLY, task.getRepeatRule());
                assertNull(task.getNextOccurrenceCreated());
            }
        } finally {
            context.deleteDatabase(databaseName);
        }
    }
}
