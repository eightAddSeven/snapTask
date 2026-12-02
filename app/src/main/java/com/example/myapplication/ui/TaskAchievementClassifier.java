package com.example.myapplication.ui;

import com.example.myapplication.data.entity.TaskEntity;

import java.util.Locale;

/** Maps task semantics and difficulty to one of the five dog companions in the star map. */
public final class TaskAchievementClassifier {

    public static final int TIER_EASY = 1;
    public static final int TIER_MEDIUM = 2;
    public static final int TIER_HARD = 3;

    public static final int DOG_CREAM = 0;
    public static final int DOG_GLASSES = 1;
    public static final int DOG_CORGI = 2;
    public static final int DOG_BORDER_COLLIE = 3;
    public static final int DOG_BANDANA = 4;

    // Kept for the legacy procedural renderer while the bitmap renderer is rolled out.
    @Deprecated public static final int VISUAL_SMALL_EARS = 0;
    @Deprecated public static final int VISUAL_POINTED_EARS = 1;
    @Deprecated public static final int VISUAL_ROUND_EARS = 2;
    @Deprecated public static final int VISUAL_BIRD = 3;
    @Deprecated public static final int VISUAL_SEA = 4;
    @Deprecated public static final int VISUAL_ELEPHANT = 5;

    private TaskAchievementClassifier() {
    }

    public static Achievement classify(TaskEntity task) {
        String category = category(task);
        int tier = difficultyTier(task == null ? null : task.getDifficulty());
        switch (category) {
            case "学习":
                return achievement(category, tier, "智慧眼镜犬", DOG_GLASSES);
            case "工作":
                return achievement(category, tier, "领航边牧", DOG_BORDER_COLLIE);
            case "运动":
                return achievement(category, tier, "勇气围巾犬", DOG_BANDANA);
            case "创作":
                return achievement(category, tier, "灵感柯基", DOG_CORGI);
            case "社交":
                return achievement(category, tier, "治愈奶油犬", DOG_CREAM);
            default:
                if (tier == TIER_HARD) {
                    return achievement("生活", tier, "勇气围巾犬", DOG_BANDANA);
                }
                if (tier == TIER_MEDIUM) {
                    return achievement("生活", tier, "灵感柯基", DOG_CORGI);
                }
                return achievement("生活", tier, "治愈奶油犬", DOG_CREAM);
        }
    }

    private static Achievement achievement(String category, int tier, String companion, int dogVariant) {
        String difficulty = tier == TIER_HARD ? "高难度"
                : (tier == TIER_MEDIUM ? "中等难度" : "低难度");
        String reward = tier == TIER_HARD
                ? "已解锁闪耀小狗 · " + companion
                : (tier == TIER_MEDIUM
                ? "已与小狗结伴 · " + companion
                : "已唤醒小狗伙伴 · " + companion);
        return new Achievement(category, difficulty, companion, reward, tier, dogVariant);
    }

    static int difficultyTier(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("hard") || normalized.contains("高")
                || normalized.contains("困难")) return TIER_HARD;
        if (normalized.contains("easy") || normalized.contains("低")
                || normalized.contains("简单")) return TIER_EASY;
        return TIER_MEDIUM;
    }

    static String category(TaskEntity task) {
        if (task == null) return "生活";
        String text = (safe(task.getProject()) + " " + safe(task.getTags()) + " "
                + safe(task.getTitle()) + " " + safe(task.getDetailContent()))
                .toLowerCase(Locale.ROOT);
        if (containsAny(text, "跑步", "健身", "运动", "训练", "瑜伽", "球赛", "游泳",
                "sport", "fitness", "workout")) return "运动";
        if (containsAny(text, "绘画", "摄影", "音乐", "写作", "创作", "剪辑", "视频", "海报",
                "creative", "design", "photo", "music")) return "创作";
        if (containsAny(text, "课程", "作业", "考试", "实验", "论文", "学习", "复习", "阅读",
                "study", "course", "exam", "homework")) return "学习";
        if (containsAny(text, "工作", "项目", "会议", "汇报", "开发", "代码", "客户", "产品",
                "work", "project", "meeting", "client")) return "工作";
        if (containsAny(text, "社团", "志愿", "聚会", "联系", "沟通", "报名", "活动", "朋友",
                "social", "club", "volunteer")) return "社交";
        return "生活";
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    public static final class Achievement {
        public final String category;
        public final String difficulty;
        public final String companion;
        public final String reward;
        public final int tier;
        public final int dogVariant;

        Achievement(String category, String difficulty, String companion, String reward,
                    int tier, int dogVariant) {
            this.category = category;
            this.difficulty = difficulty;
            this.companion = companion;
            this.reward = reward;
            this.tier = tier;
            this.dogVariant = dogVariant;
        }
    }
}
