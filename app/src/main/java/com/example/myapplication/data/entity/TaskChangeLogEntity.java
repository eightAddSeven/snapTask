package com.example.myapplication.data.entity;

public class TaskChangeLogEntity {
    private long id;
    private long taskId;
    private String oldDeadline;
    private String newDeadline;
    private String changeDescription;
    private long changeTime;

    public TaskChangeLogEntity() {}

    public TaskChangeLogEntity(long id, long taskId, String oldDeadline, String newDeadline, String changeDescription, long changeTime) {
        this.id = id;
        this.taskId = taskId;
        this.oldDeadline = oldDeadline;
        this.newDeadline = newDeadline;
        this.changeDescription = changeDescription;
        this.changeTime = changeTime;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getTaskId() { return taskId; }
    public void setTaskId(long taskId) { this.taskId = taskId; }

    public String getOldDeadline() { return oldDeadline; }
    public void setOldDeadline(String oldDeadline) { this.oldDeadline = oldDeadline; }

    public String getNewDeadline() { return newDeadline; }
    public void setNewDeadline(String newDeadline) { this.newDeadline = newDeadline; }

    public String getChangeDescription() { return changeDescription; }
    public void setChangeDescription(String changeDescription) { this.changeDescription = changeDescription; }

    public long getChangeTime() { return changeTime; }
    public void setChangeTime(long changeTime) { this.changeTime = changeTime; }
}
