package com.example.myapplication.data.entity;

public class UserProfileEntity {
    private long id;
    private String userId;
    private String username;
    private String currentRole; // 组长, 普通成员, 活动负责人
    private String avatarData;
    private long updatedAt;

    public UserProfileEntity() {}

    public UserProfileEntity(long id, String username, String currentRole) {
        this.id = id;
        this.username = username;
        this.currentRole = currentRole;
    }

    public UserProfileEntity(long id, String userId, String username, String currentRole,
                             String avatarData, long updatedAt) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.currentRole = currentRole;
        this.avatarData = avatarData;
        this.updatedAt = updatedAt;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getCurrentRole() { return currentRole; }
    public void setCurrentRole(String currentRole) { this.currentRole = currentRole; }

    public String getAvatarData() { return avatarData; }
    public void setAvatarData(String avatarData) { this.avatarData = avatarData; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}
