package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.ui.TaskAchievementClassifier;

import org.junit.Test;

public class TaskAchievementClassifierTest {

    @Test
    public void hardStudyTaskUnlocksGlassesDogAchievement() {
        TaskEntity task = task("完成高等数学实验", "课程", "hard");
        TaskAchievementClassifier.Achievement result = TaskAchievementClassifier.classify(task);
        assertEquals("学习", result.category);
        assertEquals("智慧眼镜犬", result.companion);
        assertEquals(TaskAchievementClassifier.DOG_GLASSES, result.dogVariant);
        assertEquals(TaskAchievementClassifier.TIER_HARD, result.tier);
        assertTrue(result.reward.contains("闪耀小狗"));
    }

    @Test
    public void taskTypeChangesDogCompanion() {
        TaskAchievementClassifier.Achievement sport = TaskAchievementClassifier.classify(
                task("完成五公里跑步", "健身", "medium"));
        TaskAchievementClassifier.Achievement social = TaskAchievementClassifier.classify(
                task("参加志愿活动", "社团", "medium"));
        assertEquals("勇气围巾犬", sport.companion);
        assertEquals(TaskAchievementClassifier.DOG_BANDANA, sport.dogVariant);
        assertEquals("治愈奶油犬", social.companion);
        assertEquals(TaskAchievementClassifier.DOG_CREAM, social.dogVariant);
    }

    private TaskEntity task(String title, String project, String difficulty) {
        TaskEntity task = new TaskEntity();
        task.setTitle(title);
        task.setProject(project);
        task.setDifficulty(difficulty);
        return task;
    }
}
