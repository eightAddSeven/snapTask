package com.example.myapplication.data.entity;

public class SubTaskEntity {
    private long id;
    private long taskId;
    private String title;
    private boolean isCompleted;

    public SubTaskEntity() {}

    public SubTaskEntity(long id, long taskId, String title, boolean isCompleted) {
        this.id = id;
        this.taskId = taskId;
        this.title = title;
        this.isCompleted = isCompleted;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getTaskId() { return taskId; }
    public void setTaskId(long taskId) { this.taskId = taskId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public boolean isCompleted() { return isCompleted; }
    public void setCompleted(boolean completed) { isCompleted = completed; }
}
