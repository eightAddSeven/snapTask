package com.example.myapplication;

import static org.junit.Assert.assertEquals;

import com.example.myapplication.data.entity.TaskEntity;

import org.junit.Test;

public class TaskEntityProductFieldsTest {

    @Test
    public void newTaskUsesSafeProductDefaults() {
        TaskEntity task = new TaskEntity();

        assertEquals(TaskEntity.REPEAT_NONE, task.getRepeatRule());
        assertEquals("1440", task.getReminderOffsets());
        assertEquals(TaskEntity.SYNC_PENDING, task.getSyncState());
    }

    @Test
    public void projectTagsRepeatAndMultipleRemindersRoundTrip() {
        TaskEntity task = new TaskEntity();
        task.setProject("课程");
        task.setTags("考试, 高优先级");
        task.setRepeatRule(TaskEntity.REPEAT_WEEKLY);
        task.setReminderOffsets("1440,60,15");

        assertEquals("课程", task.getProject());
        assertEquals("考试, 高优先级", task.getTags());
        assertEquals(TaskEntity.REPEAT_WEEKLY, task.getRepeatRule());
        assertEquals("1440,60,15", task.getReminderOffsets());
    }
}
