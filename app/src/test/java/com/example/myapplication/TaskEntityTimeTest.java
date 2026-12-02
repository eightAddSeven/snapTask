package com.example.myapplication;

import static org.junit.Assert.assertEquals;

import com.example.myapplication.data.entity.TaskEntity;

import org.junit.Test;

public class TaskEntityTimeTest {

    @Test
    public void deadlineTaskSeparatesCalendarEndpointFromCardText() {
        TaskEntity task = new TaskEntity();
        task.setTimeType(TaskEntity.TIME_TYPE_DEADLINE);
        task.setStartTime("2026-10-28 09:00");
        task.setEndTime("2026-10-31 18:00");
        task.setDisplayTime("现在 → 2026-10-31 18:00 截止");

        assertEquals("2026-10-31 18:00", task.getEndTime());
        assertEquals("现在 → 2026-10-31 18:00 截止", task.getDisplayTime());
    }

    @Test
    public void legacyTaskStillFallsBackToOriginalDeadline() {
        TaskEntity task = new TaskEntity();
        task.setDeadline("2026年10月30日 20:00");

        assertEquals(TaskEntity.TIME_TYPE_LEGACY, task.getTimeType());
        assertEquals("2026年10月30日 20:00", task.getEndTime());
        assertEquals("2026年10月30日 20:00", task.getDisplayTime());
    }
}
