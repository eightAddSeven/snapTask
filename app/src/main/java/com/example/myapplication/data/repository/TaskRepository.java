package com.example.myapplication.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.myapplication.data.db.AppDatabaseHelper;
import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.data.entity.UserProfileEntity;
import com.example.myapplication.reminder.TaskReminderScheduler;
import com.example.myapplication.scheduling.TaskSchedulingEngine;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Offline-first task store with per-user cloud isolation and an outbox-style retry state.
 * Local data is never cleared during cloud reconciliation.
 */
public class TaskRepository {

    public static final String ACCOUNT_PREFS = "account_state";
    public static final String ACTIVE_USER_ID = "active_user_id";
    private static final String ACCOUNT_HISTORY = "account_history";
    private static final String ACCOUNT_SEPARATOR = "\u001F";

    public static final class AccountRecord {
        private final String userId;
        private final String email;
        private final String nickname;

        AccountRecord(String userId, String email, String nickname) {
            this.userId = userId;
            this.email = email;
            this.nickname = nickname;
        }

        public String getUserId() { return userId; }
        public String getEmail() { return email; }
        public String getNickname() { return nickname; }
    }

    public interface SyncStatusListener {
        void onSyncStatus(String message, boolean error);
    }

    public interface AccountCallback {
        void onSuccess(FirebaseUser user);
        void onFailure(Throwable error);
    }

    public interface ProfileListener {
        void onProfileChanged(UserProfileEntity profile);
    }

    private final AppDatabaseHelper localDb;
    private final FirebaseFirestore cloudDb;
    private final FirebaseAuth auth;
    private final TaskReminderScheduler reminderScheduler;
    private final SharedPreferences accountPreferences;
    private final TaskSchedulingEngine schedulingEngine = new TaskSchedulingEngine();
    private final List<AccountCallback> pendingIdentityCallbacks = new ArrayList<>();
    private SyncStatusListener syncStatusListener;
    private ProfileListener profileListener;
    private boolean authenticationInFlight;

    public TaskRepository(Context context) {
        Context appContext = context.getApplicationContext();
        this.localDb = new AppDatabaseHelper(appContext);
        this.cloudDb = FirebaseFirestore.getInstance();
        this.auth = FirebaseAuth.getInstance();
        this.reminderScheduler = new TaskReminderScheduler(appContext);
        this.accountPreferences = appContext.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE);
        ensureIdentity(new AccountCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                localDb.assignUnownedTasks(user.getUid());
                initializeUserProfile(user);
                retryPendingSync();
                mergeFromCloud(null);
            }

            @Override
            public void onFailure(Throwable error) {
                notifyStatus("云端账户初始化失败，本地数据仍可正常使用", true);
            }
        });
    }

    public void setSyncStatusListener(SyncStatusListener listener) {
        this.syncStatusListener = listener;
    }

    public void setProfileListener(ProfileListener listener) {
        this.profileListener = listener;
        UserProfileEntity local = getUserProfile();
        if (listener != null && local != null) listener.onProfileChanged(local);
    }

    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public boolean isCloudReady() {
        return auth.getCurrentUser() != null;
    }

    public String getAccountLabel() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return "本地模式";
        if (user.isAnonymous()) return "安全访客账户";
        return user.getEmail() == null ? "已登录账户" : user.getEmail();
    }

    public String getAccountId() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? "" : user.getUid();
    }

    public List<AccountRecord> getAccountHistory() {
        Set<String> stored = accountPreferences.getStringSet(ACCOUNT_HISTORY, new HashSet<>());
        List<AccountRecord> result = new ArrayList<>();
        for (String value : stored) {
            if (value == null) continue;
            String[] parts = value.split(ACCOUNT_SEPARATOR, 2);
            if (parts.length != 2 || parts[1].trim().isEmpty()) continue;
            UserProfileEntity profile = localDb.getUserProfile(parts[0]);
            String nickname = profile == null ? "" : profile.getUsername();
            result.add(new AccountRecord(parts[0], parts[1], nickname == null ? "" : nickname));
        }
        String activeUid = getAccountId();
        result.sort((left, right) -> {
            if (left.userId.equals(activeUid)) return -1;
            if (right.userId.equals(activeUid)) return 1;
            return left.email.compareToIgnoreCase(right.email);
        });
        return result;
    }

    public long saveExtractedTask(TaskEntity task) {
        prepareLocalChange(task);
        long localId = localDb.insertTask(task);
        task.setId(localId);
        reminderScheduler.sync(task);
        replanOpenTasks();
        pushTask(localDb.getTaskById(localId));
        return localId;
    }

    public void updateTask(TaskEntity task) {
        prepareLocalChange(task);
        localDb.updateTask(task);
        reminderScheduler.sync(task);
        replanOpenTasks();
        pushTask(localDb.getTaskById(task.getId()));
    }

    public TaskEntity setTaskCompleted(long taskId, boolean completed,
                                       Function<TaskEntity, TaskEntity> nextOccurrenceFactory) {
        TaskEntity task = localDb.getTaskById(taskId);
        String activeOwner = getAccountId();
        if (task == null || task.isDeleted()
                || (task.getUserId() != null && !task.getUserId().isEmpty()
                        && !task.getUserId().equals(activeOwner))) return null;
        if (TaskEntity.isCompletedStatus(task.getStatus()) == completed) return task;

        TaskEntity nextOccurrence = null;
        if (!TaskEntity.REPEAT_NONE.equals(task.getRepeatRule())) {
            if (!completed && task.getNextOccurrenceCreated() == null) {
                // Older releases advanced every completed recurring task with a valid deadline.
                task.setNextOccurrenceCreated(nextOccurrenceFactory.apply(task) != null);
            } else if (completed && !Boolean.TRUE.equals(task.getNextOccurrenceCreated())) {
                nextOccurrence = nextOccurrenceFactory.apply(task);
                task.setNextOccurrenceCreated(nextOccurrence != null);
                if (nextOccurrence != null) {
                    // Separate devices completing the same occurrence converge on one successor.
                    String key = "snaptask:next-occurrence:" + task.getUuid();
                    nextOccurrence.setUuid(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString());
                    prepareLocalChange(nextOccurrence);
                }
            }
        }
        if (completed && task.getNextOccurrenceCreated() == null) {
            task.setNextOccurrenceCreated(false);
        }
        task.setStatus(completed ? TaskEntity.STATUS_COMPLETED : TaskEntity.STATUS_TODO);
        prepareLocalChange(task);
        localDb.saveTaskCompletion(task, nextOccurrence);
        reminderScheduler.sync(task);
        if (nextOccurrence != null && nextOccurrence.getId() > 0L) reminderScheduler.sync(nextOccurrence);
        replanOpenTasks();
        TaskEntity updated = localDb.getTaskById(taskId);
        pushTask(updated);
        if (nextOccurrence != null && nextOccurrence.getId() > 0L) {
            pushTask(localDb.getTaskById(nextOccurrence.getId()));
        }
        return updated;
    }

    public void deleteTask(long taskId) {
        TaskEntity task = localDb.getTaskById(taskId);
        if (task == null) return;
        task.setDeleted(true);
        task.setUpdatedAt(System.currentTimeMillis());
        task.setSyncState(TaskEntity.SYNC_PENDING);
        localDb.updateTask(task);
        reminderScheduler.cancel(taskId, true);
        pushTask(task);
        replanOpenTasks();
    }

    public List<TaskEntity> loadAllTasks() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? localDb.getAllTasks() : localDb.getAllTasks(user.getUid());
    }

    public void rescheduleTaskReminders() {
        reminderScheduler.syncAll(loadAllTasks());
    }

    /** Recomputes recommendations after any change without requiring another AI request. */
    public void replanOpenTasks() {
        FirebaseUser user = auth.getCurrentUser();
        List<TaskEntity> tasks = user == null
                ? localDb.getAllTasks() : localDb.getAllTasks(user.getUid());
        Map<Long, String> before = new HashMap<>();
        for (TaskEntity task : tasks) before.put(task.getId(), scheduleSignature(task));
        if (!schedulingEngine.replan(tasks, System.currentTimeMillis())) return;
        for (TaskEntity task : tasks) {
            if (scheduleSignature(task).equals(before.get(task.getId()))) continue;
            prepareLocalChange(task);
            localDb.updateTask(task);
            pushTask(task);
        }
    }

    private String scheduleSignature(TaskEntity task) {
        return task.getRecommendedStartTime() + "\u001F"
                + task.getRecommendedEndTime() + "\u001F"
                + task.getScheduleStatus() + "\u001F"
                + task.getScheduleReason();
    }

    /** Merge remote changes into local rows; never clears local or pending changes. */
    public void forceSyncFromCloud(Runnable onSyncCompleted) {
        mergeFromCloud(onSyncCompleted);
    }

    public void retryPendingSync() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            ensureIdentity(new AccountCallback() {
                @Override public void onSuccess(FirebaseUser ignored) { retryPendingSync(); }
                @Override public void onFailure(Throwable error) {
                    notifyStatus("等待账户连接后重试同步", true);
                }
            });
            return;
        }
        localDb.assignUnownedTasks(user.getUid());
        List<TaskEntity> pending = localDb.getTasksNeedingSync(user.getUid());
        for (TaskEntity task : pending) pushTask(task);
    }

    public void ensureIdentity(AccountCallback callback) {
        FirebaseUser current = auth.getCurrentUser();
        if (current != null) {
            rememberActiveUser(current);
            if (callback != null) callback.onSuccess(current);
            return;
        }
        if (callback != null) pendingIdentityCallbacks.add(callback);
        if (authenticationInFlight) {
            // The account bootstrap is asynchronous. Keep all callers waiting for the
            // same result instead of treating an in-flight sign-in as a failure.
            return;
        }
        authenticationInFlight = true;
        auth.signInAnonymously()
                .addOnSuccessListener(result -> {
                    authenticationInFlight = false;
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        notifyIdentityFailure(new IllegalStateException("未获得账户身份"));
                        return;
                    }
                    rememberActiveUser(user);
                    localDb.assignUnownedTasks(user.getUid());
                    initializeUserProfile(user);
                    notifyIdentitySuccess(user);
                    notifyStatus("云端安全账户已连接", false);
                })
                .addOnFailureListener(error -> {
                    authenticationInFlight = false;
                    notifyIdentityFailure(error);
                });
    }

    private void notifyIdentitySuccess(FirebaseUser user) {
        List<AccountCallback> callbacks = new ArrayList<>(pendingIdentityCallbacks);
        pendingIdentityCallbacks.clear();
        for (AccountCallback pending : callbacks) pending.onSuccess(user);
    }

    private void notifyIdentityFailure(Throwable error) {
        List<AccountCallback> callbacks = new ArrayList<>(pendingIdentityCallbacks);
        pendingIdentityCallbacks.clear();
        for (AccountCallback pending : callbacks) pending.onFailure(error);
    }

    /** Upgrade the current anonymous identity so existing cloud data keeps the same UID. */
    public void upgradeAnonymousAccount(String email, String password, AccountCallback callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onFailure(new IllegalStateException("账户尚未初始化"));
            return;
        }
        AuthCredential credential = EmailAuthProvider.getCredential(email, password);
        if (user.isAnonymous()) {
            user.linkWithCredential(credential)
                    .addOnSuccessListener(result -> {
                        FirebaseUser linked = result.getUser();
                        if (linked != null) {
                            rememberActiveUser(linked);
                            initializeUserProfile(linked);
                        }
                        if (callback != null) callback.onSuccess(linked);
                    })
                    .addOnFailureListener(error -> {
                        if (callback != null) callback.onFailure(error);
                    });
        } else {
            if (callback != null) callback.onSuccess(user);
        }
    }

    public void registerAccount(String email, String password, String nickname,
                                AccountCallback callback) {
        FirebaseUser current = auth.getCurrentUser();
        if (current != null && current.isAnonymous()) {
            updateUserProfile(nickname, null);
            upgradeAnonymousAccount(email, password, callback);
            return;
        }
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser created = result.getUser();
                    if (created == null) {
                        if (callback != null) {
                            callback.onFailure(new IllegalStateException("未获得新账户身份"));
                        }
                        return;
                    }
                    rememberActiveUser(created);
                    UserProfileEntity profile = new UserProfileEntity(
                            0L,
                            created.getUid(),
                            nickname == null || nickname.trim().isEmpty()
                                    ? defaultNickname(created) : nickname.trim(),
                            "普通成员",
                            null,
                            System.currentTimeMillis()
                    );
                    localDb.upsertUserProfile(profile);
                    notifyProfileChanged(profile);
                    pushUserProfile(profile, created);
                    mergeFromCloud(null);
                    if (callback != null) callback.onSuccess(created);
                })
                .addOnFailureListener(error -> {
                    if (callback != null) callback.onFailure(error);
                });
    }

    public void signInExistingAccount(String email, String password, AccountCallback callback) {
        FirebaseUser previous = auth.getCurrentUser();
        String previousUid = previous == null ? "" : previous.getUid();
        boolean previousWasAnonymous = previous != null && previous.isAnonymous();
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user != null) {
                        rememberActiveUser(user);
                        if (previousWasAnonymous && !previousUid.isEmpty()
                                && !previousUid.equals(user.getUid())) {
                            localDb.reassignTasks(previousUid, user.getUid());
                        }
                        initializeUserProfile(user);
                        mergeFromCloud(() -> retryPendingSync());
                    }
                    if (callback != null) callback.onSuccess(user);
                })
                .addOnFailureListener(error -> {
                    if (callback != null) callback.onFailure(error);
                });
    }

    /** Leave a registered account without deleting its local rows, then create a fresh guest scope. */
    public void switchToGuestAccount(AccountCallback callback) {
        auth.signOut();
        accountPreferences.edit().remove(ACTIVE_USER_ID).apply();
        ensureIdentity(new AccountCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                // assignUnownedTasks deliberately does not touch rows owned by the previous UID.
                localDb.assignUnownedTasks(user.getUid());
                initializeUserProfile(user);
                mergeFromCloud(null);
                if (callback != null) callback.onSuccess(user);
            }

            @Override
            public void onFailure(Throwable error) {
                if (callback != null) callback.onFailure(error);
            }
        });
    }

    public UserProfileEntity getUserProfile() {
        FirebaseUser user = auth.getCurrentUser();
        String uid = user == null
                ? accountPreferences.getString(ACTIVE_USER_ID, "")
                : user.getUid();
        UserProfileEntity profile = localDb.getUserProfile(uid);
        return profile != null ? profile : localDb.getUserProfile(null);
    }

    public void updateUserProfile(String username, String currentRole) {
        UserProfileEntity profile = getOrCreateLocalProfile();
        if (username != null && !username.trim().isEmpty()) profile.setUsername(username.trim());
        if (currentRole != null) profile.setCurrentRole(currentRole);
        profile.setUpdatedAt(System.currentTimeMillis());
        persistUserProfile(profile);
    }

    public void updateUserAvatar(String avatarData) {
        UserProfileEntity profile = getOrCreateLocalProfile();
        profile.setAvatarData(avatarData);
        profile.setUpdatedAt(System.currentTimeMillis());
        persistUserProfile(profile);
    }

    public void refreshUserProfile() {
        ensureIdentity(new AccountCallback() {
            @Override public void onSuccess(FirebaseUser user) { initializeUserProfile(user); }
            @Override public void onFailure(Throwable error) {
                notifyStatus("用户资料暂时无法从云端刷新，本地资料不受影响", true);
            }
        });
    }

    private UserProfileEntity getOrCreateLocalProfile() {
        FirebaseUser user = auth.getCurrentUser();
        String uid = user == null ? "" : user.getUid();
        UserProfileEntity profile = getUserProfile();
        if (profile == null) {
            profile = new UserProfileEntity(
                    0L,
                    uid,
                    defaultNickname(user),
                    "普通成员",
                    null,
                    System.currentTimeMillis()
            );
        } else if (!uid.isEmpty()) {
            profile.setUserId(uid);
        }
        return profile;
    }

    private void persistUserProfile(UserProfileEntity profile) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            profile.setUserId(null);
            localDb.upsertUserProfile(profile);
            notifyProfileChanged(profile);
            ensureIdentity(new AccountCallback() {
                @Override public void onSuccess(FirebaseUser signedIn) {
                    profile.setUserId(signedIn.getUid());
                    localDb.upsertUserProfile(profile);
                    pushUserProfile(profile, signedIn);
                }
                @Override public void onFailure(Throwable error) {
                    notifyStatus("资料已保存在本地，登录后自动同步", true);
                }
            });
            return;
        }
        profile.setUserId(user.getUid());
        localDb.upsertUserProfile(profile);
        notifyProfileChanged(profile);
        pushUserProfile(profile, user);
    }

    private void initializeUserProfile(FirebaseUser user) {
        if (user == null) return;
        String uid = user.getUid();
        localDb.assignUnownedUserProfile(uid);
        UserProfileEntity local = localDb.getUserProfile(uid);
        cloudDb.collection("users").document(uid).get()
                .addOnSuccessListener(document -> {
                    if (document.exists() && document.contains("nickname")) {
                        Long remoteUpdated = document.getLong("updatedAt");
                        long remoteTime = remoteUpdated == null ? 0L : remoteUpdated;
                        if (local != null && local.getUpdatedAt() > remoteTime) {
                            notifyProfileChanged(local);
                            pushUserProfile(local, user);
                            return;
                        }
                        String remoteNickname = document.getString("nickname");
                        String remoteRole = document.getString("currentRole");
                        UserProfileEntity remote = new UserProfileEntity(
                                0L,
                                uid,
                                remoteNickname == null || remoteNickname.trim().isEmpty()
                                        ? defaultNickname(user) : remoteNickname,
                                remoteRole == null || remoteRole.trim().isEmpty()
                                        ? "普通成员" : remoteRole,
                                document.getString("avatarData"),
                                remoteTime
                        );
                        localDb.upsertUserProfile(remote);
                        notifyProfileChanged(remote);
                        return;
                    }
                    UserProfileEntity initial = local;
                    if (initial == null) {
                        initial = new UserProfileEntity(
                                0L,
                                uid,
                                defaultNickname(user),
                                "普通成员",
                                null,
                                System.currentTimeMillis()
                        );
                        localDb.upsertUserProfile(initial);
                    }
                    notifyProfileChanged(initial);
                    pushUserProfile(initial, user);
                })
                .addOnFailureListener(error -> {
                    if (local != null) notifyProfileChanged(local);
                    notifyStatus("云端资料读取失败，继续使用本地资料", true);
                });
    }

    private void pushUserProfile(UserProfileEntity profile, FirebaseUser user) {
        if (profile == null || user == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("userId", user.getUid());
        data.put("nickname", profile.getUsername());
        data.put("currentRole", profile.getCurrentRole());
        data.put("avatarData", profile.getAvatarData());
        data.put("email", user.getEmail());
        data.put("updatedAt", profile.getUpdatedAt());
        cloudDb.collection("users").document(user.getUid())
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> notifyStatus("用户资料已同步", false))
                .addOnFailureListener(error ->
                        notifyStatus("资料已安全保存在本地，联网后可再次同步", true));
    }

    private String defaultNickname(FirebaseUser user) {
        String email = user == null ? null : user.getEmail();
        if (email != null && email.contains("@")) return email.substring(0, email.indexOf('@'));
        return "新用户";
    }

    private void notifyProfileChanged(UserProfileEntity profile) {
        if (profileListener != null && profile != null) profileListener.onProfileChanged(profile);
    }

    private void prepareLocalChange(TaskEntity task) {
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) task.setUserId(user.getUid());
        task.setUpdatedAt(System.currentTimeMillis());
        task.setSyncState(TaskEntity.SYNC_PENDING);
    }

    private void pushTask(TaskEntity task) {
        if (task == null || task.getUuid() == null || task.getUuid().trim().isEmpty()) return;
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            notifyStatus("任务已保存在本地，联网后自动同步", true);
            ensureIdentity(new AccountCallback() {
                @Override public void onSuccess(FirebaseUser ignored) { pushTask(task); }
                @Override public void onFailure(Throwable error) {
                    localDb.markSyncState(task.getUuid(), TaskEntity.SYNC_FAILED);
                }
            });
            return;
        }
        task.setUserId(user.getUid());
        CollectionReference tasks = userTasks(user.getUid());
        if (task.isDeleted()) {
            // Keep a synced tombstone instead of deleting the cloud document outright.
            // Otherwise another offline device cannot distinguish a deletion from a
            // document it simply has not downloaded yet and may resurrect the task.
            tasks.document(task.getUuid()).set(task)
                    .addOnSuccessListener(unused -> {
                        localDb.markSyncState(task.getUuid(), TaskEntity.SYNC_SYNCED);
                        task.setSyncState(TaskEntity.SYNC_SYNCED);
                        notifyStatus("删除已同步", false);
                    })
                    .addOnFailureListener(error -> syncFailed(task, error));
            return;
        }
        tasks.document(task.getUuid()).set(task)
                .addOnSuccessListener(unused -> {
                    localDb.markSyncState(task.getUuid(), TaskEntity.SYNC_SYNCED);
                    task.setSyncState(TaskEntity.SYNC_SYNCED);
                })
                .addOnFailureListener(error -> syncFailed(task, error));
    }

    private void mergeFromCloud(Runnable onCompleted) {
        ensureIdentity(new AccountCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                userTasks(user.getUid()).get()
                        .addOnSuccessListener(snapshot -> {
                            for (QueryDocumentSnapshot document : snapshot) {
                                TaskEntity remote = document.toObject(TaskEntity.class);
                                if (remote.getUuid() == null || remote.getUuid().trim().isEmpty()) {
                                    remote.setUuid(document.getId());
                                }
                                localDb.upsertRemoteTask(remote, user.getUid());
                            }
                            replanOpenTasks();
                            reminderScheduler.syncAll(localDb.getAllTasks(user.getUid()));
                            retryPendingSync();
                            notifyStatus("云端任务已合并", false);
                            if (onCompleted != null) onCompleted.run();
                        })
                        .addOnFailureListener(error -> {
                            Log.e("TaskRepository", "Cloud merge failed", error);
                            notifyStatus("云端同步失败，稍后将自动重试", true);
                            if (onCompleted != null) onCompleted.run();
                        });
            }

            @Override
            public void onFailure(Throwable error) {
                notifyStatus("暂时无法连接云端账户", true);
                if (onCompleted != null) onCompleted.run();
            }
        });
    }

    private CollectionReference userTasks(String uid) {
        return cloudDb.collection("users").document(uid).collection("tasks");
    }

    private void syncFailed(TaskEntity task, Throwable error) {
        Log.e("TaskRepository", "Task sync failed: " + task.getUuid(), error);
        localDb.markSyncState(task.getUuid(), TaskEntity.SYNC_FAILED);
        task.setSyncState(TaskEntity.SYNC_FAILED);
        notifyStatus("同步未完成，任务已安全保存在本地", true);
    }

    private void rememberActiveUser(FirebaseUser user) {
        if (user == null) return;
        accountPreferences.edit().putString(ACTIVE_USER_ID, user.getUid()).apply();
        if (user.isAnonymous() || user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            return;
        }
        Set<String> history = new HashSet<>(
                accountPreferences.getStringSet(ACCOUNT_HISTORY, new HashSet<>())
        );
        history.removeIf(value -> value != null && (
                value.startsWith(user.getUid() + ACCOUNT_SEPARATOR)
                        || value.endsWith(ACCOUNT_SEPARATOR + user.getEmail())
        ));
        history.add(user.getUid() + ACCOUNT_SEPARATOR + user.getEmail());
        accountPreferences.edit().putStringSet(ACCOUNT_HISTORY, history).apply();
    }

    private void notifyStatus(String message, boolean error) {
        if (syncStatusListener != null) syncStatusListener.onSyncStatus(message, error);
    }
}
