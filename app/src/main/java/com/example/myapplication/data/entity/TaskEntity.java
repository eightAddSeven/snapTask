package com.example.myapplication.data.entity;

import java.util.Locale;

public class TaskEntity {
    public static final String STATUS_TODO = "TODO";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String TIME_TYPE_RANGE = "range";
    public static final String TIME_TYPE_DEADLINE = "deadline";
    public static final String TIME_TYPE_POINT = "point";
    public static final String TIME_TYPE_UNKNOWN = "unknown";
    public static final String TIME_TYPE_LEGACY = "legacy";
    public static final String SYNC_PENDING = "PENDING";
    public static final String SYNC_SYNCED = "SYNCED";
    public static final String SYNC_FAILED = "FAILED";
    public static final String REPEAT_NONE = "none";
    public static final String REPEAT_DAILY = "daily";
    public static final String REPEAT_WEEKLY = "weekly";
    public static final String REPEAT_MONTHLY = "monthly";
    public static final String SCHEDULE_FIXED = "fixed";
    public static final String SCHEDULE_SCHEDULED = "scheduled";
    public static final String SCHEDULE_AT_RISK = "at_risk";
    public static final String SCHEDULE_IMPOSSIBLE = "impossible";
    public static final String SCHEDULE_EXPIRED = "expired";
    public static final String SCHEDULE_UNSCHEDULED = "unscheduled";

    private long id;
    private String uuid;
    private String userId;
    private String title;
    private String detailContent;
    private String owner;
    private String deadline;
    private String timeType;
    private String startTime;
    private String endTime;
    private String displayTime;
    private String location;
    private String submissionMethod;
    private String requirements;
    private String executionConditions;
    private String status; // PENDING_CONFIRMATION, TODO, COMPLETED
    private String priority; // High Priority, Medium Priority, Low Priority
    private boolean isAiInferred;
    private String evidenceSnippet;
    private long sourceMaterialId;
    private String project;
    private String tags;
    private String repeatRule;
    // Null for tasks saved before recurrence generation was tracked.
    private Boolean nextOccurrenceCreated;
    /** Comma separated minutes before deadline, for example "1440,60". */
    private String reminderOffsets;
    private float eventConfidence;
    private float timeConfidence;
    private float locationConfidence;
    /** AI estimate used by the deterministic local scheduler. */
    private int estimatedDurationMinutes;
    private String difficulty;
    private String recommendedStartTime;
    private String recommendedEndTime;
    private String scheduleStatus;
    private String scheduleReason;
    private String submissionEmail;
    private boolean autoScheduled = true;
    private long updatedAt;
    private boolean deleted;
    private String syncState;

    public TaskEntity() {}

    public TaskEntity(long id, String title, String detailContent, String owner, String deadline, String location,
                      String submissionMethod, String requirements, String executionConditions,
                      String status, String priority, boolean isAiInferred, String evidenceSnippet, long sourceMaterialId) {
        this.id = id;
        this.title = title;
        this.detailContent = detailContent;
        this.owner = owner;
        this.deadline = deadline;
        this.location = location;
        this.submissionMethod = submissionMethod;
        this.requirements = requirements;
        this.executionConditions = executionConditions;
        this.status = status;
        this.priority = priority;
        this.isAiInferred = isAiInferred;
        this.evidenceSnippet = evidenceSnippet;
        this.sourceMaterialId = sourceMaterialId;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getUuid() { return uuid; }
    public void setUuid(String uuid) { this.uuid = uuid; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDetailContent() { return detailContent; }
    public void setDetailContent(String detailContent) { this.detailContent = detailContent; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public String getTimeType() {
        if (timeType != null && !timeType.trim().isEmpty()) return timeType;
        return deadline == null || deadline.trim().isEmpty() ? TIME_TYPE_UNKNOWN : TIME_TYPE_LEGACY;
    }
    public void setTimeType(String timeType) { this.timeType = timeType; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    /** Calendar placement uses this endpoint; legacy rows fall back to deadline. */
    public String getEndTime() {
        return endTime != null && !endTime.trim().isEmpty() ? endTime : deadline;
    }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    /** Cards use this friendly value; legacy rows continue to display deadline. */
    public String getDisplayTime() {
        return displayTime != null && !displayTime.trim().isEmpty() ? displayTime : deadline;
    }
    public void setDisplayTime(String displayTime) { this.displayTime = displayTime; }

    public String getLocation() { return location != null ? location : "未指定地点"; }
    public void setLocation(String location) { this.location = location; }

    public String getSubmissionMethod() { return submissionMethod; }
    public void setSubmissionMethod(String submissionMethod) { this.submissionMethod = submissionMethod; }

    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }

    public String getExecutionConditions() { return executionConditions; }
    public void setExecutionConditions(String executionConditions) { this.executionConditions = executionConditions; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public static boolean isCompletedStatus(String status) {
        return status != null && (status.trim().toUpperCase(Locale.ROOT).contains(STATUS_COMPLETED)
                || status.contains("已完成"));
    }

    public String getPriority() { return priority != null ? priority : "High Priority"; }
    public void setPriority(String priority) { this.priority = priority; }

    public boolean isAiInferred() { return isAiInferred; }
    public void setAiInferred(boolean aiInferred) { isAiInferred = aiInferred; }

    public String getEvidenceSnippet() { return evidenceSnippet; }
    public void setEvidenceSnippet(String evidenceSnippet) { this.evidenceSnippet = evidenceSnippet; }

    public long getSourceMaterialId() { return sourceMaterialId; }
    public void setSourceMaterialId(long sourceMaterialId) { this.sourceMaterialId = sourceMaterialId; }

    public String getProject() { return project == null ? "" : project; }
    public void setProject(String project) { this.project = project; }

    public String getTags() { return tags == null ? "" : tags; }
    public void setTags(String tags) { this.tags = tags; }

    public String getRepeatRule() {
        return repeatRule == null || repeatRule.trim().isEmpty() ? REPEAT_NONE : repeatRule;
    }
    public void setRepeatRule(String repeatRule) { this.repeatRule = repeatRule; }

    public Boolean getNextOccurrenceCreated() { return nextOccurrenceCreated; }
    public void setNextOccurrenceCreated(Boolean nextOccurrenceCreated) {
        this.nextOccurrenceCreated = nextOccurrenceCreated;
    }

    public String getReminderOffsets() {
        return reminderOffsets == null || reminderOffsets.trim().isEmpty() ? "1440" : reminderOffsets;
    }
    public void setReminderOffsets(String reminderOffsets) { this.reminderOffsets = reminderOffsets; }

    public float getEventConfidence() { return eventConfidence; }
    public void setEventConfidence(float eventConfidence) { this.eventConfidence = eventConfidence; }

    public float getTimeConfidence() { return timeConfidence; }
    public void setTimeConfidence(float timeConfidence) { this.timeConfidence = timeConfidence; }

    public float getLocationConfidence() { return locationConfidence; }
    public void setLocationConfidence(float locationConfidence) { this.locationConfidence = locationConfidence; }

    public int getEstimatedDurationMinutes() {
        return estimatedDurationMinutes > 0 ? estimatedDurationMinutes : 60;
    }
    public void setEstimatedDurationMinutes(int estimatedDurationMinutes) {
        this.estimatedDurationMinutes = Math.max(0, estimatedDurationMinutes);
    }

    public String getDifficulty() {
        return difficulty == null || difficulty.trim().isEmpty() ? "medium" : difficulty;
    }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public String getRecommendedStartTime() {
        return recommendedStartTime == null ? "" : recommendedStartTime;
    }
    public void setRecommendedStartTime(String recommendedStartTime) {
        this.recommendedStartTime = recommendedStartTime;
    }

    public String getRecommendedEndTime() {
        return recommendedEndTime == null ? "" : recommendedEndTime;
    }
    public void setRecommendedEndTime(String recommendedEndTime) {
        this.recommendedEndTime = recommendedEndTime;
    }

    public String getScheduleStatus() {
        return scheduleStatus == null || scheduleStatus.trim().isEmpty()
                ? SCHEDULE_UNSCHEDULED : scheduleStatus;
    }
    public void setScheduleStatus(String scheduleStatus) { this.scheduleStatus = scheduleStatus; }

    public String getScheduleReason() { return scheduleReason == null ? "" : scheduleReason; }
    public void setScheduleReason(String scheduleReason) { this.scheduleReason = scheduleReason; }

    public String getSubmissionEmail() { return submissionEmail == null ? "" : submissionEmail; }
    public void setSubmissionEmail(String submissionEmail) { this.submissionEmail = submissionEmail; }

    public boolean isAutoScheduled() { return autoScheduled; }
    public void setAutoScheduled(boolean autoScheduled) { this.autoScheduled = autoScheduled; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public String getSyncState() {
        return syncState == null || syncState.trim().isEmpty() ? SYNC_PENDING : syncState;
    }
    public void setSyncState(String syncState) { this.syncState = syncState; }
}
