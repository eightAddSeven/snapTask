package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.reminder.TaskDeadlineParser;
import com.example.myapplication.scheduling.TaskSchedulingEngine;

import org.junit.Test;

import java.util.Arrays;

public class TaskSchedulingEngineTest {

    @Test
    public void schedulesHighPriorityBeforeLowPriorityAndAvoidsFixedRange() {
        long now = TaskDeadlineParser.parse("2026-11-12 09:00", 0L);
        TaskEntity fixed = task("实验课", TaskEntity.TIME_TYPE_RANGE, "High Priority", 60);
        fixed.setStartTime("2026-11-12 09:30");
        fixed.setEndTime("2026-11-12 10:30");

        TaskEntity high = task("提交作业", TaskEntity.TIME_TYPE_DEADLINE, "High Priority", 60);
        high.setEndTime("2026-11-12 13:00");
        TaskEntity low = task("整理笔记", TaskEntity.TIME_TYPE_DEADLINE, "Low Priority", 60);
        low.setEndTime("2026-11-12 18:00");

        new TaskSchedulingEngine().replan(Arrays.asList(low, fixed, high), now);

        assertEquals("2026-11-12 10:30", high.getRecommendedStartTime());
        assertEquals("2026-11-12 11:30", low.getRecommendedStartTime());
        assertEquals(TaskEntity.SCHEDULE_FIXED, fixed.getScheduleStatus());
    }

    @Test
    public void marksExpiredAndImpossibleDeadlines() {
        long now = TaskDeadlineParser.parse("2026-11-12 09:00", 0L);
        TaskEntity expired = task("过期任务", TaskEntity.TIME_TYPE_DEADLINE, "High Priority", 30);
        expired.setEndTime("2026-11-12 08:00");
        TaskEntity impossible = task("来不及任务", TaskEntity.TIME_TYPE_DEADLINE, "High Priority", 120);
        impossible.setEndTime("2026-11-12 10:00");

        new TaskSchedulingEngine().replan(Arrays.asList(expired, impossible), now);

        assertEquals(TaskEntity.SCHEDULE_EXPIRED, expired.getScheduleStatus());
        assertEquals(TaskEntity.SCHEDULE_IMPOSSIBLE, impossible.getScheduleStatus());
        assertTrue(impossible.getScheduleReason().contains("无法"));
    }

    private TaskEntity task(String title, String type, String priority, int duration) {
        TaskEntity task = new TaskEntity();
        task.setTitle(title);
        task.setTimeType(type);
        task.setPriority(priority);
        task.setEstimatedDurationMinutes(duration);
        task.setStatus("TODO");
        task.setAutoScheduled(true);
        return task;
    }
}
