package com.example.myapplication;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.util.Base64;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.myapplication.ai.AiTaskAnalyzer;
import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.data.entity.UserProfileEntity;
import com.example.myapplication.data.repository.TaskRepository;
import com.example.myapplication.notification.AnnouncementSync;
import com.example.myapplication.notification.NotificationInboxActivity;
import com.example.myapplication.notification.NotificationStore;
import com.example.myapplication.notification.PersonalAlarmReceiver;
import com.example.myapplication.reminder.TaskDeadlineParser;
import com.example.myapplication.ui.NotchedCardDrawable;
import com.example.myapplication.ui.OcrHighlightView;
import com.example.myapplication.ui.TaskConstellationView;
import com.example.myapplication.util.TaskDateMatcher;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import com.google.firebase.auth.FirebaseUser;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private FrameLayout contentContainer;
    private View layoutCalendar, layoutProfile, bottomNavLayout;
    private View cardAvatar, headerAddBtn, layoutNotification, layoutChips;
    private View notificationUnreadDot;
    private NotificationStore notificationStore;
    private AnnouncementSync announcementSync;
    private final Runnable onInboxChanged = this::updateNotificationBadge;
    private View reviewFilterChip, progressFilterChip;
    private View taskFilterButton;
    private ImageView navCalendar, navProfile, fabAddIcon;
    private TextView headerTitle, reviewCount, progressCount;
    private View slidingWhiteBg;
    private int whiteColor, blackColor;

    private static final int TAB_HOME = 0;
    private static final int TAB_CALENDAR = 1;
    private static final int TAB_PROFILE = 2;
    private int currentTab = TAB_HOME;

    private static final int FILTER_PROGRESS = 0;
    private static final int FILTER_REVIEW = 1;
    private int taskFilterMode = FILTER_PROGRESS;

    private String userNickname = "";
    private Uri currentAvatarUri = null;
    private String currentAvatarData = null;
    private Bitmap currentAvatarBitmap = null;
    private String activeProfileUserId = null;
    private ActivityResultLauncher<String[]> pickAvatarLauncher;
    private ActivityResultLauncher<String[]> pickTaskImageLauncher;
    private ActivityResultLauncher<String> notificationPermissionLauncher;
    private ActivityResultLauncher<IntentSenderRequest> deleteImageLauncher;
    private Uri pendingDeleteImageUri;
    private View activeGlassNotice;
    private Runnable activeGlassNoticeDismissal;

    private final Calendar activeCalendar = Calendar.getInstance();
    private TaskRepository taskRepository;
    private AiTaskAnalyzer aiTaskAnalyzer;
    private SharedPreferences privacyPreferences;
    private String taskSearchQuery = "";
    private String taskProjectFilter = "";
    private String taskTagFilter = "";
    private String taskPriorityFilter = "";
    private String latestSyncStatus = "云同步正在初始化";
    private TextView visibleAccountStatusView;

    private static final String PRIVACY_PREFS = "privacy_consent";
    private static final String AI_TEXT_CONSENT = "ai_text_consent";
    private static final long AI_ANALYSIS_TIMEOUT_MS = 38_000L;

    // Home surfaces stay deliberately quiet. Optical/glass accents are reserved for AI states.
    private final int[] morandiColors = new int[]{
            0xFF292B2A, // Ink
            0xFFC9D99A, // Muted lime
            0xFFB8B4D4, // Muted lavender
            0xFF9FB2A0, // Sage
            0xFFA5B7C3, // Mist blue
            0xFFC5A8AA, // Dusty rose
            0xFFB8A69D, // Clay
            0xFF8296A0  // Slate
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        
        taskRepository = new TaskRepository(this);
        aiTaskAnalyzer = new AiTaskAnalyzer(taskRepository);
        privacyPreferences = getSharedPreferences(PRIVACY_PREFS, MODE_PRIVATE);

        UserProfileEntity profile = taskRepository.getUserProfile();
        if (profile != null && profile.getUsername() != null) {
            userNickname = profile.getUsername();
            activeProfileUserId = profile.getUserId();
            currentAvatarData = profile.getAvatarData();
            currentAvatarBitmap = decodeAvatarData(currentAvatarData);
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        contentContainer = findViewById(R.id.contentContainer);
        layoutCalendar = findViewById(R.id.layoutCalendar);
        layoutProfile = findViewById(R.id.layoutProfile);
        bottomNavLayout = findViewById(R.id.bottomNavLayout);
        navCalendar = findViewById(R.id.navCalendar);
        navProfile = findViewById(R.id.navProfile);
        fabAddIcon = findViewById(R.id.fabAddIcon);
        slidingWhiteBg = findViewById(R.id.slidingWhiteBg);
        cardAvatar = findViewById(R.id.cardAvatar);
        headerAddBtn = findViewById(R.id.headerAddBtn);
        layoutNotification = findViewById(R.id.layoutNotification);
        notificationUnreadDot = findViewById(R.id.notificationUnreadDot);
        notificationStore = NotificationStore.get(this);
        announcementSync = new AnnouncementSync(this, onInboxChanged);
        layoutNotification.setOnClickListener(v -> startActivity(new Intent(this, NotificationInboxActivity.class)));
        layoutChips = findViewById(R.id.layoutChips);
        headerTitle = findViewById(R.id.tvHeaderTitle);
        reviewCount = findViewById(R.id.tvReviewCount);
        progressCount = findViewById(R.id.tvProgressCount);
        reviewFilterChip = findViewById(R.id.filterReviewChip);
        progressFilterChip = findViewById(R.id.filterProgressChip);
        taskFilterButton = findViewById(R.id.btnTaskFilter);

        taskRepository.setSyncStatusListener((message, error) -> runOnUiThread(() -> {
            latestSyncStatus = message;
            if (visibleAccountStatusView != null && visibleAccountStatusView.isAttachedToWindow()) {
                visibleAccountStatusView.setText(
                        taskRepository.getAccountLabel() + "\n" + latestSyncStatus);
            }
            if (error) showLiquidGlassMessage(message);
        }));
        taskRepository.setProfileListener(remoteProfile -> runOnUiThread(() ->
                applyUserProfile(remoteProfile)));
        taskRepository.refreshUserProfile();

        whiteColor = ContextCompat.getColor(this, R.color.white);
        blackColor = ContextCompat.getColor(this, R.color.black);

        pickAvatarLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        try {
                            getContentResolver().takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            );
                        } catch (SecurityException ignored) {
                            // Some document providers grant only a temporary URI. The compressed
                            // cloud copy below remains the durable source after this session.
                        }
                        currentAvatarUri = uri;
                        currentAvatarBitmap = null;
                        updateAllAvatars(currentAvatarUri);
                        showLiquidGlassMessage("正在保存头像…");
                        new Thread(() -> {
                            String encoded = encodeAvatarForProfile(uri);
                            runOnUiThread(() -> {
                                if (encoded == null || encoded.isEmpty()) {
                                    showLiquidGlassMessage("头像读取失败，请重新选择");
                                    return;
                                }
                                currentAvatarData = encoded;
                                currentAvatarBitmap = decodeAvatarData(encoded);
                                taskRepository.updateUserAvatar(encoded);
                                showLiquidGlassMessage("头像已保存并同步");
                            });
                        }, "profile-avatar-encoder").start();
                    }
                }
        );

        pickTaskImageLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                imageUri -> {
                    if (imageUri != null) processTaskImage(imageUri);
                }
        );

        deleteImageLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    Uri completedUri = pendingDeleteImageUri;
                    pendingDeleteImageUri = null;
                    if (result.getResultCode() == RESULT_OK) {
                        showLiquidGlassMessage("原截图已删除");
                    } else if (completedUri != null) {
                        showLiquidGlassMessage("已保留原截图");
                    }
                }
        );

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) taskRepository.rescheduleTaskReminders();
                }
        );
        taskRepository.rescheduleTaskReminders();
        PersonalAlarmReceiver.restore(this);
        requestNotificationPermissionIfNeeded();

        updateTaskFilterChips();
        updateFilterButtonState();
        loadTaskListView();
        currentTab = TAB_HOME;
        resetNavToCenter();
        updateAppChrome();

        if (cardAvatar != null) {
            cardAvatar.setOnClickListener(v -> openAvatarImagePicker());
        }

        layoutCalendar.setOnClickListener(v -> {
            if (currentTab == TAB_CALENDAR) {
                currentTab = TAB_HOME;
                updateAppChrome();
                loadTaskListView();
                resetNavToCenter();
            } else {
                currentTab = TAB_CALENDAR;
                updateAppChrome();
                loadCalendarView();
                float distance = bottomNavLayout.getWidth() / 3f;
                animateWhiteBgTo(-distance, navCalendar);
            }
        });

        layoutProfile.setOnClickListener(v -> {
            if (currentTab == TAB_PROFILE) {
                currentTab = TAB_HOME;
                updateAppChrome();
                loadTaskListView();
                resetNavToCenter();
            } else {
                currentTab = TAB_PROFILE;
                updateAppChrome();
                loadProfileView();
                float distance = bottomNavLayout.getWidth() / 3f;
                animateWhiteBgTo(distance, navProfile);
            }
        });

        View fabAdd = findViewById(R.id.fabAdd);
        View.OnClickListener addListener = v -> {
            if (currentTab != TAB_HOME) {
                currentTab = TAB_HOME;
                updateAppChrome();
                loadTaskListView();
            }
            resetNavToCenter();
            showImportDialog();
        };
        fabAdd.setOnClickListener(addListener);
        headerAddBtn.setOnClickListener(addListener);

        reviewFilterChip.setOnClickListener(v -> selectTaskFilter(FILTER_REVIEW));
        progressFilterChip.setOnClickListener(v -> selectTaskFilter(FILTER_PROGRESS));
        taskFilterButton.setOnClickListener(v -> showTaskFilterDialog());
        handleSharedIntent(getIntent());
    }

    @Override
    protected void onStart() {
        super.onStart();
        notificationStore.addListener(onInboxChanged);
        announcementSync.start();
        updateNotificationBadge();
    }

    @Override
    protected void onStop() {
        announcementSync.stop();
        notificationStore.removeListener(onInboxChanged);
        super.onStop();
    }

    private void updateNotificationBadge() {
        boolean unread = notificationStore.hasUnread(NotificationStore.currentOwner());
        notificationUnreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
        layoutNotification.setContentDescription(getString(unread ? R.string.inbox_title_unread : R.string.inbox_title));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleSharedIntent(intent);
    }

    private void animateWhiteBgTo(float targetTranslationX, ImageView activeIcon) {
        slidingWhiteBg.animate()
                .translationX(targetTranslationX)
                .setDuration(280)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .start();

        navCalendar.setImageTintList(ColorStateList.valueOf(whiteColor));
        fabAddIcon.setImageTintList(ColorStateList.valueOf(whiteColor));
        navProfile.setImageTintList(ColorStateList.valueOf(whiteColor));

        if (activeIcon != null) {
            activeIcon.setImageTintList(ColorStateList.valueOf(blackColor));
        }
    }

    private void resetNavToCenter() {
        animateWhiteBgTo(0f, fabAddIcon);
    }

    private void updateAppChrome() {
        boolean isHome = currentTab == TAB_HOME;
        boolean isCalendar = currentTab == TAB_CALENDAR;

        cardAvatar.setVisibility(currentTab == TAB_PROFILE ? View.GONE : View.VISIBLE);
        layoutNotification.setVisibility(currentTab == TAB_PROFILE ? View.GONE : View.VISIBLE);
        headerAddBtn.setVisibility(isHome ? View.VISIBLE : View.GONE);
        headerTitle.setVisibility(isCalendar ? View.VISIBLE : View.GONE);
        layoutChips.setVisibility(isHome ? View.VISIBLE : View.GONE);

        ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) contentContainer.getLayoutParams();
        params.topToTop = ConstraintLayout.LayoutParams.UNSET;
        params.topToBottom = ConstraintLayout.LayoutParams.UNSET;
        if (isHome) {
            params.topToBottom = R.id.layoutChips;
            params.topMargin = dpToPx(12);
        } else if (isCalendar) {
            params.topToBottom = R.id.cardAvatar;
            params.topMargin = dpToPx(12);
        } else {
            params.topToTop = ConstraintLayout.LayoutParams.PARENT_ID;
            params.topMargin = 0;
        }
        contentContainer.setLayoutParams(params);
    }

    private int getPriorityWeight(String priority) {
        if (priority == null) return 2;
        if (priority.contains("High") || priority.contains("高") || priority.contains("紧急")) return 3;
        if (priority.contains("Medium") || priority.contains("中")) return 2;
        if (priority.contains("Low") || priority.contains("低")) return 1;
        return 2;
    }

    private boolean isTaskCompleted(TaskEntity task) {
        return task != null && TaskEntity.isCompletedStatus(task.getStatus());
    }

    private void updateTaskStatusCounts(List<TaskEntity> tasks) {
        int completed = 0;
        int inProgress = 0;
        if (tasks != null) {
            for (TaskEntity task : tasks) {
                if (isTaskCompleted(task)) {
                    completed++;
                } else {
                    inProgress++;
                }
            }
        }
        reviewCount.setText(String.valueOf(completed));
        progressCount.setText(String.valueOf(inProgress));
    }

    private void selectTaskFilter(int filterMode) {
        if (taskFilterMode == filterMode) return;
        taskFilterMode = filterMode;
        updateTaskFilterChips();
        loadTaskListView();
        contentContainer.setAlpha(0f);
        contentContainer.setTranslationY(dpToPx(8));
        contentContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220L)
                .start();
    }

    private void updateTaskFilterChips() {
        boolean reviewSelected = taskFilterMode == FILTER_REVIEW;

        reviewFilterChip.setBackgroundResource(
                reviewSelected ? R.drawable.bg_chip_lime_pill : R.drawable.bg_chip_grey_pill
        );
        progressFilterChip.setBackgroundResource(
                reviewSelected ? R.drawable.bg_chip_grey_pill : R.drawable.bg_chip_lime_pill
        );
        reviewCount.setBackgroundResource(
                reviewSelected ? R.drawable.bg_badge_lime_circle : R.drawable.bg_circle_white
        );
        progressCount.setBackgroundResource(
                reviewSelected ? R.drawable.bg_circle_white : R.drawable.bg_badge_lime_circle
        );

        reviewFilterChip.setSelected(reviewSelected);
        progressFilterChip.setSelected(!reviewSelected);
        reviewFilterChip.animate().scaleX(reviewSelected ? 1.02f : 1f)
                .scaleY(reviewSelected ? 1.02f : 1f).setDuration(160L).start();
        progressFilterChip.animate().scaleX(reviewSelected ? 1f : 1.02f)
                .scaleY(reviewSelected ? 1f : 1.02f).setDuration(160L).start();
    }

    private void loadTaskListView() {
        contentContainer.removeAllViews();
        View taskListView = LayoutInflater.from(this).inflate(R.layout.layout_task_list_view, contentContainer, false);
        contentContainer.addView(taskListView);

        LinearLayout listContainer = taskListView.findViewById(th("taskListContainer"));
        if (listContainer != null) {
            List<TaskEntity> allTasks = taskRepository.loadAllTasks();
            updateTaskStatusCounts(allTasks);

            List<TaskEntity> tasks = new ArrayList<>();
            if (allTasks != null) {
                for (TaskEntity task : allTasks) {
                    boolean completed = isTaskCompleted(task);
                    if ((taskFilterMode == FILTER_REVIEW && completed)
                            || (taskFilterMode == FILTER_PROGRESS && !completed)) {
                        if (!matchesTaskFilters(task)) continue;
                        tasks.add(task);
                    }
                }
            }

            if (tasks.isEmpty()) {
                listContainer.removeAllViews();
                TextView tvEmpty = new TextView(this);
                boolean hasAdvancedFilter = hasActiveAdvancedFilter();
                tvEmpty.setText(hasAdvancedFilter
                        ? "没有符合筛选条件的任务\n点击上方“筛选”调整条件"
                        : (taskFilterMode == FILTER_REVIEW
                        ? "暂无已完成任务\n完成的任务会收纳在这里"
                        : "暂无未完成任务\n点击下方 '+' 按钮添加新的待办"));
                tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                tvEmpty.setTextSize(15f);
                tvEmpty.setGravity(Gravity.CENTER);
                tvEmpty.setPadding(0, Math.round(80 * getResources().getDisplayMetrics().density), 0, 0);
                listContainer.addView(tvEmpty);
                return;
            }

            // Home always groups by the user's explicit priority first. Risk and the
            // recommended execution window only break ties inside the same priority.
            Collections.sort(tasks, this::compareTaskPriorityOrder);

            listContainer.removeAllViews();
            int index = 0;

            for (TaskEntity task : tasks) {
                View cardView = LayoutInflater.from(this).inflate(R.layout.item_task_card, listContainer, false);
                
                CardView cardContainer = cardView.findViewById(th("cardContainer"));
                TextView tvTitle = cardView.findViewById(th("tvTaskTitle"));
                TextView tvTime = cardView.findViewById(th("tvTaskTime"));
                TextView tvPriority = cardView.findViewById(th("tvTaskPriority"));
                TextView tvPlan = cardView.findViewById(th("tvTaskPlan"));
                View btnArrow = cardView.findViewById(th("btnArrowContainer"));

                tvTitle.setText(task.getTitle());
                tvTime.setText(getTaskDisplayTime(task));
                tvPriority.setText(task.getPriority());
                tvPlan.setText(buildTaskPlanLabel(task));

                int selectedColor = morandiColors[index % morandiColors.length];

                applyInterlockingCardShape(cardView, cardContainer, selectedColor, index, tasks.size());
                applyTaskCardPalette(cardView, selectedColor);

                cardView.setOnTouchListener(new View.OnTouchListener() {
                    private float startX, startY;

                    @Override
                    public boolean onTouch(View v, MotionEvent event) {
                        switch (event.getAction()) {
                            case MotionEvent.ACTION_DOWN:
                                startX = event.getX();
                                startY = event.getY();
                                v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(120).start();
                                if (btnArrow != null) btnArrow.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120).start();
                                return true;

                            case MotionEvent.ACTION_UP:
                                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180).start();
                                if (btnArrow != null) btnArrow.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180).start();
                                float deltaX = Math.abs(event.getX() - startX);
                                float deltaY = Math.abs(event.getY() - startY);
                                if (deltaX < 20 && deltaY < 20) {
                                    v.postDelayed(() -> loadTaskDetailView(task, selectedColor), 100);
                                }
                                return true;

                            case MotionEvent.ACTION_CANCEL:
                                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180).start();
                                if (btnArrow != null) btnArrow.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180).start();
                                return true;
                        }
                        return false;
                    }
                });

                listContainer.addView(cardView);
                index++;
            }
        }
    }

    private boolean matchesTaskFilters(TaskEntity task) {
        String query = taskSearchQuery.trim().toLowerCase(Locale.ROOT);
        if (!query.isEmpty()) {
            String searchable = ((task.getTitle() == null ? "" : task.getTitle()) + " "
                    + (task.getDetailContent() == null ? "" : task.getDetailContent()) + " "
                    + task.getLocation() + " " + task.getProject() + " " + task.getTags())
                    .toLowerCase(Locale.ROOT);
            if (!searchable.contains(query)) return false;
        }
        if (!taskProjectFilter.trim().isEmpty()
                && !task.getProject().toLowerCase(Locale.ROOT)
                .contains(taskProjectFilter.trim().toLowerCase(Locale.ROOT))) {
            return false;
        }
        if (!taskTagFilter.trim().isEmpty()
                && !task.getTags().toLowerCase(Locale.ROOT)
                .contains(taskTagFilter.trim().toLowerCase(Locale.ROOT))) {
            return false;
        }
        return taskPriorityFilter.isEmpty()
                || normalizePriority(task.getPriority()).equals(taskPriorityFilter);
    }

    private int compareTaskPriorityOrder(TaskEntity left, TaskEntity right) {
        int priority = Integer.compare(
                getPriorityWeight(right.getPriority()),
                getPriorityWeight(left.getPriority())
        );
        if (priority != 0) return priority;
        int risk = Integer.compare(scheduleRiskWeight(right), scheduleRiskWeight(left));
        if (risk != 0) return risk;
        long now = System.currentTimeMillis();
        long leftStart = TaskDeadlineParser.parse(left.getRecommendedStartTime(), now);
        long rightStart = TaskDeadlineParser.parse(right.getRecommendedStartTime(), now);
        if (leftStart > 0L || rightStart > 0L) {
            if (leftStart <= 0L) return 1;
            if (rightStart <= 0L) return -1;
            int byStart = Long.compare(leftStart, rightStart);
            if (byStart != 0) return byStart;
        }
        long leftDeadline = TaskDeadlineParser.parse(left.getEndTime(), now);
        long rightDeadline = TaskDeadlineParser.parse(right.getEndTime(), now);
        if (leftDeadline > 0L || rightDeadline > 0L) {
            if (leftDeadline <= 0L) return 1;
            if (rightDeadline <= 0L) return -1;
            int byDeadline = Long.compare(leftDeadline, rightDeadline);
            if (byDeadline != 0) return byDeadline;
        }
        String leftTitle = left.getTitle() == null ? "" : left.getTitle();
        String rightTitle = right.getTitle() == null ? "" : right.getTitle();
        return leftTitle.compareToIgnoreCase(rightTitle);
    }

    private int scheduleRiskWeight(TaskEntity task) {
        String status = task.getScheduleStatus();
        if (TaskEntity.SCHEDULE_EXPIRED.equals(status)) return 4;
        if (TaskEntity.SCHEDULE_IMPOSSIBLE.equals(status)) return 3;
        if (TaskEntity.SCHEDULE_AT_RISK.equals(status)) return 2;
        return 1;
    }

    private String buildTaskPlanLabel(TaskEntity task) {
        String start = task.getRecommendedStartTime();
        String recommendation = start.isEmpty() ? "待排程" : "建议 " + start;
        String email = task.getSubmissionEmail().isEmpty() ? "" : " · 提交邮箱已记录";
        return recommendation + " · " + getScheduleStatusLabel(task.getScheduleStatus()) + email;
    }

    private void showTaskFilterDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_task_filters, null, false);
        EditText search = view.findViewById(th("etFilterSearch"));
        EditText project = view.findViewById(th("etFilterProject"));
        EditText tag = view.findViewById(th("etFilterTag"));
        TextView all = view.findViewById(th("filterPriorityAll"));
        TextView high = view.findViewById(th("filterPriorityHigh"));
        TextView medium = view.findViewById(th("filterPriorityMedium"));
        TextView low = view.findViewById(th("filterPriorityLow"));
        Button clear = view.findViewById(th("btnClearFilters"));
        Button apply = view.findViewById(th("btnApplyFilters"));

        search.setText(taskSearchQuery);
        project.setText(taskProjectFilter);
        tag.setText(taskTagFilter);
        String[] selectedPriority = {taskPriorityFilter};
        Runnable refresh = () -> updateFilterPriorityOptions(all, high, medium, low, selectedPriority[0]);
        all.setOnClickListener(v -> { selectedPriority[0] = ""; refresh.run(); });
        high.setOnClickListener(v -> { selectedPriority[0] = "High Priority"; refresh.run(); });
        medium.setOnClickListener(v -> { selectedPriority[0] = "Medium Priority"; refresh.run(); });
        low.setOnClickListener(v -> { selectedPriority[0] = "Low Priority"; refresh.run(); });
        refresh.run();

        AlertDialog dialog = createRoundedDialog(view);
        clear.setOnClickListener(v -> {
            taskSearchQuery = "";
            taskProjectFilter = "";
            taskTagFilter = "";
            taskPriorityFilter = "";
            updateFilterButtonState();
            dialog.dismiss();
            loadTaskListView();
        });
        apply.setOnClickListener(v -> {
            taskSearchQuery = search.getText().toString().trim();
            taskProjectFilter = project.getText().toString().trim();
            taskTagFilter = tag.getText().toString().trim();
            taskPriorityFilter = selectedPriority[0];
            updateFilterButtonState();
            dialog.dismiss();
            loadTaskListView();
        });
        dialog.show();
    }

    private void updateFilterPriorityOptions(TextView all,
                                             TextView high,
                                             TextView medium,
                                             TextView low,
                                             String selected) {
        TextView[] options = {all, high, medium, low};
        String[] values = {"", "High Priority", "Medium Priority", "Low Priority"};
        for (int i = 0; i < options.length; i++) {
            boolean active = values[i].equals(selected);
            options[i].setBackgroundResource(active
                    ? R.drawable.bg_filter_chip_active
                    : R.drawable.bg_chip_normal);
            options[i].setTextColor(ContextCompat.getColor(this,
                    active ? R.color.text_dark : R.color.text_secondary));
            options[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void updateFilterButtonState() {
        boolean active = hasActiveAdvancedFilter();
        taskFilterButton.setBackgroundResource(active
                ? R.drawable.bg_chip_lime_pill
                : R.drawable.bg_chip_grey_pill);
        taskFilterButton.setContentDescription(active ? "筛选已启用" : "搜索与筛选");
    }

    private boolean hasActiveAdvancedFilter() {
        return !taskSearchQuery.isEmpty() || !taskProjectFilter.isEmpty()
                || !taskTagFilter.isEmpty() || !taskPriorityFilter.isEmpty();
    }

    private AlertDialog createRoundedDialog(View content) {
        AlertDialog dialog = new AlertDialog.Builder(this).setView(content).create();
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                dialog.getWindow().setDimAmount(0.5f);
                dialog.getWindow().setLayout(
                        getResources().getDisplayMetrics().widthPixels - dpToPx(32),
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }
        });
        return dialog;
    }

    private Dialog createSettingsDrawer(View content) {
        Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout host = (FrameLayout) LayoutInflater.from(this)
                .inflate(R.layout.dialog_settings_drawer_host, null, false);
        View scrim = host.findViewById(th("settingsDrawerScrim"));
        FrameLayout panel = host.findViewById(th("settingsDrawerPanel"));
        panel.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        dialog.setContentView(host);
        dialog.setCanceledOnTouchOutside(false);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            dialog.getWindow().setStatusBarColor(Color.TRANSPARENT);
            dialog.getWindow().setNavigationBarColor(Color.BLACK);
            WindowCompat.setDecorFitsSystemWindows(dialog.getWindow(), false);
        }
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() == null) return;
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int drawerWidth = Math.min((int) (screenWidth * 0.80f), dpToPx(390));
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
            dialog.getWindow().getDecorView().setPadding(0, 0, 0, 0);

            ViewGroup.LayoutParams panelParams = panel.getLayoutParams();
            panelParams.width = drawerWidth;
            panelParams.height = ViewGroup.LayoutParams.MATCH_PARENT;
            panel.setLayoutParams(panelParams);

            int left = content.getPaddingLeft();
            int top = content.getPaddingTop();
            int right = content.getPaddingRight();
            int bottom = content.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(host, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                FrameLayout.LayoutParams insetPanelParams =
                        (FrameLayout.LayoutParams) panel.getLayoutParams();
                insetPanelParams.bottomMargin = bars.bottom;
                panel.setLayoutParams(insetPanelParams);
                content.setPadding(left, top + bars.top, right, bottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(host);

            scrim.setAlpha(0f);
            panel.setTranslationX(drawerWidth);
            scrim.animate().alpha(1f).setDuration(220L).start();
            panel.animate()
                    .translationX(0f)
                    .setDuration(320L)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        });
        scrim.setOnClickListener(v -> dismissSettingsDrawer(dialog, null));
        dialog.setOnKeyListener((ignored, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                dismissSettingsDrawer(dialog, null);
                return true;
            }
            return false;
        });
        return dialog;
    }

    private void dismissSettingsDrawer(Dialog dialog, Runnable afterDismiss) {
        View panel = dialog.findViewById(th("settingsDrawerPanel"));
        View scrim = dialog.findViewById(th("settingsDrawerScrim"));
        if (panel == null || !panel.isEnabled()) return;
        panel.setEnabled(false);
        if (scrim != null) scrim.animate().alpha(0f).setDuration(180L).start();
        panel.animate()
                .translationX(Math.max(panel.getWidth(), dpToPx(280)))
                .setDuration(240L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    dialog.dismiss();
                    if (afterDismiss != null) afterDismiss.run();
                })
                .start();
    }

    private void loadTaskDetailView(TaskEntity task, int color) {
        contentContainer.removeAllViews();
        View detailView = LayoutInflater.from(this).inflate(R.layout.layout_task_detail, contentContainer, false);
        contentContainer.addView(detailView);

        ImageView btnBack = detailView.findViewById(th("btnBackDetail"));
        View btnEdit = detailView.findViewById(th("btnEditDetail"));
        View btnDelete = detailView.findViewById(th("btnDeleteDetail"));
        CardView cardOverview = detailView.findViewById(th("cardDetailOverview"));
        TextView tvTitle = detailView.findViewById(th("tvDetailTitle"));
        TextView tvLocation = detailView.findViewById(th("tvDetailLocation"));
        TextView tvTime = detailView.findViewById(th("tvDetailTime"));
        TextView tvOwner = detailView.findViewById(th("tvDetailOwner"));
        TextView tvPriority = detailView.findViewById(th("tvDetailPriority"));
        TextView tvContent = detailView.findViewById(th("tvDetailContent"));
        TextView tvStatus = detailView.findViewById(th("tvDetailStatus"));
        TextView tvProjectTags = detailView.findViewById(th("tvDetailProjectTags"));
        TextView tvRepeatReminder = detailView.findViewById(th("tvDetailRepeatReminder"));
        TextView tvExecutionPlan = detailView.findViewById(th("tvDetailExecutionPlan"));
        TextView tvSubmissionEmail = detailView.findViewById(th("tvDetailSubmissionEmail"));
        Button btnComplete = detailView.findViewById(th("btnCompleteTask"));
        Button btnPostpone = detailView.findViewById(th("btnPostponeTask"));
        Button btnSystemCalendar = detailView.findViewById(th("btnAddSystemCalendar"));

        // Detail is part of the regular task system, so keep it neutral rather than glassy.
        cardOverview.setCardBackgroundColor(ContextCompat.getColor(this, R.color.home_card_ink));

        tvTitle.setText(task.getTitle());
        tvLocation.setText(task.getLocation());
        tvTime.setText(getTaskDisplayTime(task));
        tvOwner.setText(task.getOwner());
        tvPriority.setText(task.getPriority());
        tvContent.setText(task.getDetailContent() != null ? task.getDetailContent() : task.getEvidenceSnippet());
        boolean completed = isTaskCompleted(task);
        int statusLabel = completed ? R.string.task_status_completed : R.string.task_status_todo;
        if ("PENDING_CONFIRMATION".equalsIgnoreCase(task.getStatus())) {
            statusLabel = R.string.task_status_pending_confirmation;
        }
        tvStatus.setText(getString(R.string.task_detail_status, getString(statusLabel)));
        tvProjectTags.setText(buildProjectTagLabel(task));
        tvProjectTags.setVisibility(tvProjectTags.getText().length() == 0 ? View.GONE : View.VISIBLE);
        tvRepeatReminder.setText(buildRepeatReminderLabel(task));
        tvExecutionPlan.setText(buildDetailExecutionPlan(task));
        if (task.getSubmissionEmail().isEmpty()) {
            tvSubmissionEmail.setVisibility(View.GONE);
        } else {
            tvSubmissionEmail.setVisibility(View.VISIBLE);
            tvSubmissionEmail.setText("重要接收邮箱 · " + task.getSubmissionEmail());
        }

        if (completed) {
            btnComplete.setText(R.string.task_restore_todo);
            btnComplete.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.home_card_sage));
            btnPostpone.setEnabled(false);
            btnPostpone.setAlpha(0.45f);
        }

        btnBack.setOnClickListener(v -> {
            if (currentTab == TAB_PROFILE) {
                loadProfileView();
            } else if (currentTab == TAB_CALENDAR) {
                loadCalendarView();
            } else {
                loadTaskListView();
            }
        });

        // Edit Task
        btnEdit.setOnClickListener(v -> showEditTaskDialog(task, () -> loadTaskDetailView(task, color)));

        // Delete Task
        btnDelete.setOnClickListener(v -> showGlassConfirmation(
                "删除这项待办？",
                "删除后将无法恢复，请确认是否继续。",
                "确认删除",
                () -> {
                    taskRepository.deleteTask(task.getId());
                    showLiquidGlassMessage("任务已删除");
                    loadTaskListView();
                }
        ));

        btnComplete.setOnClickListener(v -> {
            TaskEntity updated = taskRepository.setTaskCompleted(task.getId(), !completed, this::createNextOccurrence);
            if (updated == null) {
                showLiquidGlassMessage(getString(R.string.task_status_update_unavailable));
                return;
            }
            int scrollY = detailView.getScrollY();
            loadTaskDetailView(updated, color);
            View updatedDetail = contentContainer.getChildAt(0);
            updatedDetail.post(() -> updatedDetail.scrollTo(0, scrollY));
            updateTaskStatusCounts(taskRepository.loadAllTasks());
            showLiquidGlassMessage(getString(completed ? R.string.task_restored_todo : R.string.task_marked_completed));
        });

        btnPostpone.setOnClickListener(v -> {
            if (postponeTaskByOneDay(task)) {
                taskRepository.updateTask(task);
                tvTime.setText(getTaskDisplayTime(task));
                tvRepeatReminder.setText(buildRepeatReminderLabel(task));
                tvExecutionPlan.setText(buildDetailExecutionPlan(task));
                showLiquidGlassMessage("已延期一天，并重新安排提醒");
            } else {
                showLiquidGlassMessage("当前任务没有可延期的有效时间");
            }
        });

        btnSystemCalendar.setOnClickListener(v -> addTaskToSystemCalendar(task));
    }

    private void showEditTaskDialog(TaskEntity task, Runnable onSaved) {
        LayoutInflater inflater = LayoutInflater.from(this);
        View dialogView = inflater.inflate(R.layout.dialog_edit_task, null);

        EditText etTitle = dialogView.findViewById(th("etEditTitle"));
        EditText etLocation = dialogView.findViewById(th("etEditLocation"));
        EditText etDeadline = dialogView.findViewById(th("etEditDeadline"));
        EditText etDuration = dialogView.findViewById(th("etEditDuration"));
        EditText etSubmissionEmail = dialogView.findViewById(th("etEditSubmissionEmail"));
        CheckBox checkAutoSchedule = dialogView.findViewById(th("checkAutoSchedule"));
        EditText etProject = dialogView.findViewById(th("etEditProject"));
        EditText etTags = dialogView.findViewById(th("etEditTags"));
        EditText etOwner = dialogView.findViewById(th("etEditOwner"));
        EditText etContent = dialogView.findViewById(th("etEditContent"));
        TextView priorityLow = dialogView.findViewById(th("priorityLowOption"));
        TextView priorityMedium = dialogView.findViewById(th("priorityMediumOption"));
        TextView priorityHigh = dialogView.findViewById(th("priorityHighOption"));
        TextView repeatNone = dialogView.findViewById(th("repeatNoneOption"));
        TextView repeatDaily = dialogView.findViewById(th("repeatDailyOption"));
        TextView repeatWeekly = dialogView.findViewById(th("repeatWeeklyOption"));
        TextView repeatMonthly = dialogView.findViewById(th("repeatMonthlyOption"));
        CheckBox reminderDay = dialogView.findViewById(th("reminderDayOption"));
        CheckBox reminderHour = dialogView.findViewById(th("reminderHourOption"));
        CheckBox reminderFifteen = dialogView.findViewById(th("reminderFifteenOption"));
        Button btnCancel = dialogView.findViewById(th("btnCancelTaskEdit"));
        Button btnSave = dialogView.findViewById(th("btnSaveTaskEdit"));

        etTitle.setText(task.getTitle());
        etLocation.setText(task.getLocation());
        etDeadline.setText(task.getEndTime());
        etDuration.setText(String.valueOf(task.getEstimatedDurationMinutes()));
        etSubmissionEmail.setText(task.getSubmissionEmail());
        checkAutoSchedule.setChecked(task.isAutoScheduled());
        etProject.setText(task.getProject());
        etTags.setText(task.getTags());
        etOwner.setText(task.getOwner());
        etContent.setText(task.getDetailContent());
        reminderDay.setChecked(hasReminderOffset(task.getReminderOffsets(), 1440));
        reminderHour.setChecked(hasReminderOffset(task.getReminderOffsets(), 60));
        reminderFifteen.setChecked(hasReminderOffset(task.getReminderOffsets(), 15));

        String[] selectedPriority = {normalizePriority(task.getPriority())};
        Runnable refreshPriorityOptions = () -> updatePriorityOptions(
                priorityLow,
                priorityMedium,
                priorityHigh,
                selectedPriority[0]
        );
        priorityLow.setOnClickListener(v -> {
            selectedPriority[0] = "Low Priority";
            refreshPriorityOptions.run();
        });
        priorityMedium.setOnClickListener(v -> {
            selectedPriority[0] = "Medium Priority";
            refreshPriorityOptions.run();
        });
        priorityHigh.setOnClickListener(v -> {
            selectedPriority[0] = "High Priority";
            refreshPriorityOptions.run();
        });
        refreshPriorityOptions.run();

        String[] selectedRepeat = {task.getRepeatRule()};
        Runnable refreshRepeat = () -> updateRepeatOptions(
                repeatNone, repeatDaily, repeatWeekly, repeatMonthly, selectedRepeat[0]);
        repeatNone.setOnClickListener(v -> { selectedRepeat[0] = TaskEntity.REPEAT_NONE; refreshRepeat.run(); });
        repeatDaily.setOnClickListener(v -> { selectedRepeat[0] = TaskEntity.REPEAT_DAILY; refreshRepeat.run(); });
        repeatWeekly.setOnClickListener(v -> { selectedRepeat[0] = TaskEntity.REPEAT_WEEKLY; refreshRepeat.run(); });
        repeatMonthly.setOnClickListener(v -> { selectedRepeat[0] = TaskEntity.REPEAT_MONTHLY; refreshRepeat.run(); });
        refreshRepeat.run();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            task.setTitle(etTitle.getText().toString().trim());
            task.setLocation(etLocation.getText().toString().trim());
            applyEditedTaskTime(task, etDeadline.getText().toString().trim());
            task.setProject(etProject.getText().toString().trim());
            task.setTags(etTags.getText().toString().trim());
            task.setOwner(etOwner.getText().toString().trim());
            task.setDetailContent(etContent.getText().toString().trim());
            task.setPriority(selectedPriority[0]);
            task.setEstimatedDurationMinutes(parseDurationMinutes(etDuration.getText().toString()));
            task.setSubmissionEmail(etSubmissionEmail.getText().toString().trim().toLowerCase(Locale.ROOT));
            task.setAutoScheduled(checkAutoSchedule.isChecked());
            task.setRepeatRule(selectedRepeat[0]);
            task.setReminderOffsets(buildReminderOffsets(
                    reminderDay.isChecked(), reminderHour.isChecked(), reminderFifteen.isChecked()));

            taskRepository.updateTask(task);
            requestNotificationPermissionIfNeeded();
            showLiquidGlassMessage("任务信息已更新");
            dialog.dismiss();
            if (onSaved != null) onSaved.run();
        });

        dialog.show();
    }

    private int parseDurationMinutes(String value) {
        try {
            return Math.max(15, Math.min(720, Integer.parseInt(value.trim())));
        } catch (RuntimeException ignored) {
            return 60;
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || notificationPermissionLauncher == null
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }

        long now = System.currentTimeMillis();
        List<TaskEntity> tasks = taskRepository.loadAllTasks();
        if (tasks == null) return;
        for (TaskEntity task : tasks) {
            if (!isTaskCompleted(task)
                    && TaskDeadlineParser.parse(task.getEndTime(), now) > now) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
    }

    private String buildProjectTagLabel(TaskEntity task) {
        StringBuilder label = new StringBuilder();
        if (!task.getProject().trim().isEmpty()) label.append("项目 · ").append(task.getProject().trim());
        if (!task.getTags().trim().isEmpty()) {
            if (label.length() > 0) label.append("    ");
            label.append("标签 · ").append(task.getTags().trim());
        }
        return label.toString();
    }

    private String buildRepeatReminderLabel(TaskEntity task) {
        String repeat;
        switch (task.getRepeatRule()) {
            case TaskEntity.REPEAT_DAILY: repeat = "每天重复"; break;
            case TaskEntity.REPEAT_WEEKLY: repeat = "每周重复"; break;
            case TaskEntity.REPEAT_MONTHLY: repeat = "每月重复"; break;
            default: repeat = "不重复";
        }
        List<String> reminders = new ArrayList<>();
        if (hasReminderOffset(task.getReminderOffsets(), 1440)) reminders.add("提前1天");
        if (hasReminderOffset(task.getReminderOffsets(), 60)) reminders.add("提前1小时");
        if (hasReminderOffset(task.getReminderOffsets(), 15)) reminders.add("提前15分钟");
        StringBuilder reminderLabel = new StringBuilder();
        for (String reminder : reminders) {
            if (reminderLabel.length() > 0) reminderLabel.append("、");
            reminderLabel.append(reminder);
        }
        return "重复 · " + repeat + "    提醒 · "
                + (reminderLabel.length() == 0 ? "未设置" : reminderLabel.toString());
    }

    private String buildDetailExecutionPlan(TaskEntity task) {
        String window = task.getRecommendedStartTime().isEmpty()
                ? "暂无可用执行窗口"
                : task.getRecommendedStartTime() + " → " + task.getRecommendedEndTime();
        return "智能排程 · " + getScheduleStatusLabel(task.getScheduleStatus())
                + "\n" + window
                + "\n预计 " + formatDuration(task.getEstimatedDurationMinutes())
                + " · " + getDifficultyLabel(task.getDifficulty())
                + (task.getScheduleReason().isEmpty() ? "" : "\n" + task.getScheduleReason());
    }

    private TaskEntity createNextOccurrence(TaskEntity completed) {
        String shiftedEnd = shiftTime(completed.getEndTime(), completed.getRepeatRule());
        if (shiftedEnd == null) return null;
        String shiftedStart = shiftTime(completed.getStartTime(), completed.getRepeatRule());
        TaskEntity next = new TaskEntity();
        next.setTitle(completed.getTitle());
        next.setDetailContent(completed.getDetailContent());
        next.setOwner(completed.getOwner());
        next.setLocation(completed.getLocation());
        next.setSubmissionMethod(completed.getSubmissionMethod());
        next.setRequirements(completed.getRequirements());
        next.setExecutionConditions(completed.getExecutionConditions());
        next.setStatus(TaskEntity.STATUS_TODO);
        next.setPriority(completed.getPriority());
        next.setAiInferred(completed.isAiInferred());
        next.setEvidenceSnippet(completed.getEvidenceSnippet());
        next.setTimeType(completed.getTimeType());
        next.setStartTime(shiftedStart == null ? shiftedEnd : shiftedStart);
        next.setEndTime(shiftedEnd);
        next.setDeadline(shiftedEnd);
        next.setDisplayTime(buildShiftedDisplayTime(next));
        next.setProject(completed.getProject());
        next.setTags(completed.getTags());
        next.setRepeatRule(completed.getRepeatRule());
        next.setReminderOffsets(completed.getReminderOffsets());
        next.setEventConfidence(completed.getEventConfidence());
        next.setTimeConfidence(completed.getTimeConfidence());
        next.setLocationConfidence(completed.getLocationConfidence());
        next.setEstimatedDurationMinutes(completed.getEstimatedDurationMinutes());
        next.setDifficulty(completed.getDifficulty());
        next.setSubmissionEmail(completed.getSubmissionEmail());
        next.setAutoScheduled(completed.isAutoScheduled());
        return next;
    }

    private boolean postponeTaskByOneDay(TaskEntity task) {
        String shiftedEnd = shiftTime(task.getEndTime(), "day");
        if (shiftedEnd == null) return false;
        String shiftedStart = shiftTime(task.getStartTime(), "day");
        task.setEndTime(shiftedEnd);
        task.setDeadline(shiftedEnd);
        if (shiftedStart != null) task.setStartTime(shiftedStart);
        task.setDisplayTime(buildShiftedDisplayTime(task));
        return true;
    }

    private String shiftTime(String value, String rule) {
        if (value == null || value.trim().isEmpty()) return null;
        long parsed = TaskDeadlineParser.parse(value, System.currentTimeMillis());
        if (parsed <= 0L) return null;
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(parsed);
        if (TaskEntity.REPEAT_MONTHLY.equals(rule)) {
            calendar.add(Calendar.MONTH, 1);
        } else if (TaskEntity.REPEAT_WEEKLY.equals(rule)) {
            calendar.add(Calendar.DAY_OF_MONTH, 7);
        } else {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(calendar.getTime());
    }

    private String buildShiftedDisplayTime(TaskEntity task) {
        if (TaskEntity.TIME_TYPE_DEADLINE.equals(task.getTimeType())) {
            return "现在 → " + task.getEndTime() + " 截止";
        }
        if (TaskEntity.TIME_TYPE_RANGE.equals(task.getTimeType())) {
            return task.getStartTime() + " → " + task.getEndTime();
        }
        return task.getEndTime();
    }

    private void addTaskToSystemCalendar(TaskEntity task) {
        long end = TaskDeadlineParser.parse(task.getEndTime(), System.currentTimeMillis());
        if (end <= 0L) {
            showLiquidGlassMessage("请先为任务设置有效时间");
            return;
        }
        long start = TaskDeadlineParser.parse(task.getStartTime(), System.currentTimeMillis());
        if (start <= 0L || start > end) start = Math.max(System.currentTimeMillis(), end - 60L * 60L * 1000L);
        Intent insert = new Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                .putExtra(CalendarContract.Events.TITLE, task.getTitle())
                .putExtra(CalendarContract.Events.DESCRIPTION, task.getDetailContent())
                .putExtra(CalendarContract.Events.EVENT_LOCATION, task.getLocation());
        if (insert.resolveActivity(getPackageManager()) != null) {
            startActivity(insert);
        } else {
            showLiquidGlassMessage("设备上没有可用的系统日历");
        }
    }

    private String normalizePriority(String priority) {
        int weight = getPriorityWeight(priority);
        if (weight >= 3) return "High Priority";
        if (weight <= 1) return "Low Priority";
        return "Medium Priority";
    }

    private void updatePriorityOptions(TextView low,
                                       TextView medium,
                                       TextView high,
                                       String selectedPriority) {
        stylePriorityOption(low, "Low Priority".equals(selectedPriority));
        stylePriorityOption(medium, "Medium Priority".equals(selectedPriority));
        stylePriorityOption(high, "High Priority".equals(selectedPriority));
    }

    private void stylePriorityOption(TextView option, boolean selected) {
        if (option == null) return;
        option.setBackgroundResource(selected
                ? R.drawable.bg_edit_chip_morandi_active
                : R.drawable.bg_edit_field);
        option.setTextColor(ContextCompat.getColor(
                this,
                selected ? R.color.text_dark : R.color.text_secondary
        ));
        option.animate()
                .scaleX(selected ? 1f : 0.96f)
                .scaleY(selected ? 1f : 0.96f)
                .setDuration(150L)
                .start();
    }

    private void loadCalendarView() {
        contentContainer.removeAllViews();
        View calView = LayoutInflater.from(this).inflate(R.layout.layout_calendar_view, contentContainer, false);
        contentContainer.addView(calView);

        TextView tvMonthYear = calView.findViewById(th("tvCurrentMonthYear"));
        LinearLayout calendarContainer = calView.findViewById(th("calendarContainer"));
        ImageView btnPrev = calView.findViewById(th("btnPrevMonth"));
        ImageView btnNext = calView.findViewById(th("btnNextMonth"));
        TextView tvSelectedDateLabel = calView.findViewById(th("tvSelectedDateLabel"));
        LinearLayout calTaskListContainer = calView.findViewById(th("calTaskListContainer"));

        updateCalendarGrid(tvMonthYear, calendarContainer, tvSelectedDateLabel, calTaskListContainer);

        btnPrev.setOnClickListener(v -> {
            activeCalendar.add(Calendar.MONTH, -1);
            updateCalendarGrid(tvMonthYear, calendarContainer, tvSelectedDateLabel, calTaskListContainer);
        });

        btnNext.setOnClickListener(v -> {
            activeCalendar.add(Calendar.MONTH, 1);
            updateCalendarGrid(tvMonthYear, calendarContainer, tvSelectedDateLabel, calTaskListContainer);
        });
    }

    private List<TaskEntity> getTasksForDay(List<TaskEntity> allTasks, int year, int month, int day) {
        List<TaskEntity> result = new ArrayList<>();
        if (allTasks == null) return result;

        for (TaskEntity task : allTasks) {
            if (matchesTaskCalendarDay(task, year, month, day)) result.add(task);
        }
        return result;
    }

    private boolean matchesTaskCalendarDay(TaskEntity task, int year, int month, int day) {
        if (task == null) return false;
        return TaskDateMatcher.matches(task.getEndTime(), year, month, day, Calendar.getInstance());
    }

    private void updateCalendarGrid(TextView tvMonthYear, LinearLayout calendarContainer, TextView tvSelectedDateLabel, LinearLayout calTaskListContainer) {
        calendarContainer.removeAllViews();

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy年 M月", Locale.CHINA);
        tvMonthYear.setText(sdf.format(activeCalendar.getTime()));

        Calendar tempCal = (Calendar) activeCalendar.clone();
        tempCal.set(Calendar.DAY_OF_MONTH, 1);
        int firstDayOfWeek = tempCal.get(Calendar.DAY_OF_WEEK) - 1; // 0 = Sunday
        int maxDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH);

        Calendar todayCal = Calendar.getInstance();
        boolean isCurrentMonth = (todayCal.get(Calendar.YEAR) == activeCalendar.get(Calendar.YEAR) &&
                                  todayCal.get(Calendar.MONTH) == activeCalendar.get(Calendar.MONTH));
        int todayDay = todayCal.get(Calendar.DAY_OF_MONTH);
        int activeYear = activeCalendar.get(Calendar.YEAR);
        int activeMonth = activeCalendar.get(Calendar.MONTH);

        List<TaskEntity> allTasks = taskRepository.loadAllTasks();

        LinearLayout currentRow = new LinearLayout(this);
        currentRow.setOrientation(LinearLayout.HORIZONTAL);
        currentRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        currentRow.setGravity(Gravity.CENTER_HORIZONTAL);
        calendarContainer.addView(currentRow);

        int colCount = 0;

        for (int i = 0; i < firstDayOfWeek; i++) {
            TextView emptyCell = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dpToPx(48), 1.0f);
            emptyCell.setLayoutParams(params);
            currentRow.addView(emptyCell);
            colCount++;
        }

        for (int day = 1; day <= maxDays; day++) {
            if (colCount == 7) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                currentRow.setGravity(Gravity.CENTER_HORIZONTAL);
                calendarContainer.addView(currentRow);
                colCount = 0;
            }

            FrameLayout cellLayout = new FrameLayout(this);
            LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(0, dpToPx(48), 1.0f);
            cellLayout.setLayoutParams(cellParams);

            TextView tvNum = new TextView(this);
            FrameLayout.LayoutParams numParams = new FrameLayout.LayoutParams(dpToPx(36), dpToPx(36));
            numParams.gravity = Gravity.CENTER;
            tvNum.setLayoutParams(numParams);
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setText(String.valueOf(day));
            tvNum.setTextSize(14f);

            List<TaskEntity> dayTasks = getTasksForDay(allTasks, activeYear, activeMonth, day);
            boolean hasTask = !dayTasks.isEmpty();
            boolean isToday = (isCurrentMonth && day == todayDay);
            boolean isSelected = day == activeCalendar.get(Calendar.DAY_OF_MONTH);

            if (isSelected) {
                tvNum.setBackgroundResource(R.drawable.bg_circle_filled_lime);
                tvNum.setTextColor(ContextCompat.getColor(this, R.color.text_dark));
                tvNum.setTypeface(null, Typeface.BOLD);
            } else if (hasTask) {
                // Distribute colors for tasks in the calendar grid!
                long hash = 0;
                for (TaskEntity t : dayTasks) hash += t.getId();
                int dotColor = morandiColors[(int) (Math.abs(hash) % morandiColors.length)];
                
                android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
                gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                gd.setColor(dotColor);
                tvNum.setBackground(gd);
                tvNum.setTextColor(ContextCompat.getColor(this, R.color.white));
                tvNum.setTypeface(null, Typeface.BOLD);
            } else {
                tvNum.setBackgroundResource(R.drawable.bg_circle_grey_solid);
                tvNum.setTextColor(ContextCompat.getColor(this, R.color.text_dark));
            }

            cellLayout.addView(tvNum);

            if (isToday) {
                View dot = new View(this);
                FrameLayout.LayoutParams dotParams = new FrameLayout.LayoutParams(dpToPx(4), dpToPx(4));
                dotParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                dotParams.bottomMargin = dpToPx(2);
                dot.setLayoutParams(dotParams);
                dot.setBackgroundResource(R.drawable.bg_circle_lime);
                cellLayout.addView(dot);
            }

            final int currentDay = day;
            cellLayout.setOnClickListener(v -> {
                activeCalendar.set(Calendar.DAY_OF_MONTH, currentDay);
                updateCalendarGrid(tvMonthYear, calendarContainer, tvSelectedDateLabel, calTaskListContainer);
            });

            currentRow.addView(cellLayout);
            colCount++;
        }

        // Keep the final, incomplete week on the same seven-column grid as the weekday header.
        while (colCount > 0 && colCount < 7) {
            View emptyCell = new View(this);
            emptyCell.setLayoutParams(new LinearLayout.LayoutParams(0, dpToPx(48), 1.0f));
            currentRow.addView(emptyCell);
            colCount++;
        }

        int selectedDay = activeCalendar.get(Calendar.DAY_OF_MONTH);
        int selectedMonth = activeMonth + 1;
        tvSelectedDateLabel.setText(selectedMonth + "月 " + selectedDay + "日的安排");
        renderCalendarTasksForDay(
                selectedMonth,
                selectedDay,
                getTasksForDay(allTasks, activeYear, activeMonth, selectedDay),
                calTaskListContainer
        );
    }

    private void renderCalendarTasksForDay(int month, int day, List<TaskEntity> dayTasks, LinearLayout calTaskListContainer) {
        if (calTaskListContainer == null) return;
        calTaskListContainer.removeAllViews();

        if (dayTasks == null || dayTasks.isEmpty()) {
            View emptyView = LayoutInflater.from(this).inflate(
                    R.layout.view_calendar_empty,
                    calTaskListContainer,
                    false
            );
            TextView message = emptyView.findViewById(th("tvCalendarEmptyMessage"));
            message.setText(month + "月" + day + "日还没有安排任务");
            calTaskListContainer.addView(emptyView);
            return;
        }

        int index = 0;
        for (TaskEntity task : dayTasks) {
            View cardView = LayoutInflater.from(this).inflate(R.layout.item_task_card, calTaskListContainer, false);
            
            CardView cardContainer = cardView.findViewById(th("cardContainer"));
            TextView tvTitle = cardView.findViewById(th("tvTaskTitle"));
            TextView tvTime = cardView.findViewById(th("tvTaskTime"));
            TextView tvPriority = cardView.findViewById(th("tvTaskPriority"));

            tvTitle.setText(task.getTitle());
            tvTime.setText(getTaskDisplayTime(task));
            tvPriority.setText(task.getPriority());

            int selectedColor = morandiColors[index % morandiColors.length];
            applyInterlockingCardShape(cardView, cardContainer, selectedColor, index, dayTasks.size());
            applyTaskCardPalette(cardView, selectedColor);

            cardView.setOnClickListener(v -> loadTaskDetailView(task, selectedColor));
            calTaskListContainer.addView(cardView);
            index++;
        }
    }

    private void updateRepeatOptions(TextView none,
                                     TextView daily,
                                     TextView weekly,
                                     TextView monthly,
                                     String selected) {
        TextView[] options = {none, daily, weekly, monthly};
        String[] values = {
                TaskEntity.REPEAT_NONE,
                TaskEntity.REPEAT_DAILY,
                TaskEntity.REPEAT_WEEKLY,
                TaskEntity.REPEAT_MONTHLY
        };
        for (int index = 0; index < options.length; index++) {
            boolean active = values[index].equals(selected);
            options[index].setBackgroundResource(active
                    ? R.drawable.bg_edit_chip_morandi_active
                    : R.drawable.bg_edit_field);
            options[index].setTextColor(ContextCompat.getColor(this,
                    active ? R.color.text_dark : R.color.text_secondary));
            options[index].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private boolean hasReminderOffset(String offsets, int expected) {
        if (offsets == null) return false;
        for (String part : offsets.split(",")) {
            try {
                if (Integer.parseInt(part.trim()) == expected) return true;
            } catch (NumberFormatException ignored) {
                // Ignore malformed legacy values.
            }
        }
        return false;
    }

    private String buildReminderOffsets(boolean day, boolean hour, boolean fifteenMinutes) {
        List<String> offsets = new ArrayList<>();
        if (day) offsets.add("1440");
        if (hour) offsets.add("60");
        if (fifteenMinutes) offsets.add("15");
        if (offsets.isEmpty()) return "1440";
        StringBuilder result = new StringBuilder();
        for (String offset : offsets) {
            if (result.length() > 0) result.append(',');
            result.append(offset);
        }
        return result.toString();
    }

    private void openAvatarImagePicker() {
        pickAvatarLauncher.launch(new String[]{"image/*"});
    }

    private void openTaskImagePicker() {
        pickTaskImageLauncher.launch(new String[]{"image/*"});
    }

    @SuppressWarnings("deprecation")
    private void handleSharedIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String type = intent.getType() == null ? "" : intent.getType();
        if (type.startsWith("image/")) {
            Uri sharedImage = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (sharedImage == null && intent.getClipData() != null
                    && intent.getClipData().getItemCount() > 0) {
                sharedImage = intent.getClipData().getItemAt(0).getUri();
            }
            if (sharedImage != null) {
                Uri imageToProcess = sharedImage;
                findViewById(R.id.main).post(() -> processTaskImage(imageToProcess));
            } else {
                showLiquidGlassMessage("没有读取到分享的图片");
            }
        } else {
            String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (sharedText != null && !sharedText.trim().isEmpty()) {
                findViewById(R.id.main).post(() -> showImportDialog(sharedText.trim()));
            } else {
                showLiquidGlassMessage("没有读取到分享的文字");
            }
        }
        intent.setAction(null);
    }

    private void updateAllAvatars(Uri uri) {
        ImageView ivAvatarHeader = findViewById(R.id.ivAvatar);
        bindUserAvatar(ivAvatarHeader, uri);
        ImageView ivProfileAvatar = contentContainer.findViewById(th("ivProfileAvatar"));
        bindUserAvatar(ivProfileAvatar, uri);
    }

    private void updateAllAvatars(Bitmap bitmap) {
        ImageView ivAvatarHeader = findViewById(R.id.ivAvatar);
        bindUserAvatar(ivAvatarHeader, bitmap);
        ImageView ivProfileAvatar = contentContainer.findViewById(th("ivProfileAvatar"));
        bindUserAvatar(ivProfileAvatar, bitmap);
    }

    private void bindUserAvatar(ImageView imageView, Uri uri) {
        if (imageView == null || uri == null) return;
        // The header's default icon uses padding. A real photo must fill the complete circle.
        imageView.setPadding(0, 0, 0, 0);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setImageURI(null);
        imageView.setImageURI(uri);
    }

    private void bindUserAvatar(ImageView imageView, Bitmap bitmap) {
        if (imageView == null || bitmap == null) return;
        imageView.setPadding(0, 0, 0, 0);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setImageBitmap(bitmap);
    }

    private void applyUserProfile(UserProfileEntity profile) {
        if (profile == null) return;
        boolean userChanged = activeProfileUserId != null
                && profile.getUserId() != null
                && !activeProfileUserId.equals(profile.getUserId());
        activeProfileUserId = profile.getUserId();
        if (profile.getUsername() != null && !profile.getUsername().trim().isEmpty()) {
            userNickname = profile.getUsername().trim();
        }
        bindProfileIdentity(
                contentContainer.findViewById(th("tvProfileNickname")),
                contentContainer.findViewById(th("btnEditNickname")),
                contentContainer.findViewById(th("tvProfileRole"))
        );
        if (profile.getAvatarData() != null && !profile.getAvatarData().isEmpty()
                && !profile.getAvatarData().equals(currentAvatarData)) {
            Bitmap restored = decodeAvatarData(profile.getAvatarData());
            if (restored != null) {
                currentAvatarData = profile.getAvatarData();
                currentAvatarBitmap = restored;
                currentAvatarUri = null;
                updateAllAvatars(restored);
            }
        } else if (userChanged) {
            currentAvatarUri = null;
            currentAvatarData = null;
            currentAvatarBitmap = null;
            resetAllAvatars();
        } else if (currentAvatarBitmap != null) {
            updateAllAvatars(currentAvatarBitmap);
        }
    }

    private void resetAllAvatars() {
        ImageView headerAvatar = findViewById(R.id.ivAvatar);
        if (headerAvatar != null) {
            headerAvatar.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));
            headerAvatar.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            headerAvatar.setImageResource(R.drawable.ic_default_avatar);
        }
        ImageView profileAvatar = contentContainer.findViewById(th("ivProfileAvatar"));
        if (profileAvatar != null) {
            profileAvatar.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
            profileAvatar.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            profileAvatar.setImageResource(R.drawable.ic_default_avatar);
        }
    }

    private String encodeAvatarForProfile(Uri uri) {
        if (uri == null) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream stream = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(stream, null, bounds);
            }
            int sampleSize = 1;
            while (bounds.outWidth / sampleSize > 512 || bounds.outHeight / sampleSize > 512) {
                sampleSize *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sampleSize;
            Bitmap decoded;
            try (InputStream stream = getContentResolver().openInputStream(uri)) {
                decoded = BitmapFactory.decodeStream(stream, null, options);
            }
            if (decoded == null) return null;
            int maxSide = Math.max(decoded.getWidth(), decoded.getHeight());
            float scale = maxSide > 320 ? 320f / maxSide : 1f;
            Bitmap compact = scale < 1f
                    ? Bitmap.createScaledBitmap(
                            decoded,
                            Math.max(1, Math.round(decoded.getWidth() * scale)),
                            Math.max(1, Math.round(decoded.getHeight() * scale)),
                            true
                    )
                    : decoded;
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            compact.compress(Bitmap.CompressFormat.JPEG, 82, output);
            if (compact != decoded) compact.recycle();
            decoded.recycle();
            return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
        } catch (IOException | SecurityException error) {
            return null;
        }
    }

    private Bitmap decodeAvatarData(String avatarData) {
        if (avatarData == null || avatarData.trim().isEmpty()) return null;
        try {
            byte[] bytes = Base64.decode(avatarData, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private void showLiquidGlassMessage(String message) {
        FrameLayout host = findViewById(android.R.id.content);
        if (host == null || message == null || message.trim().isEmpty()) return;

        if (activeGlassNotice != null) {
            if (activeGlassNoticeDismissal != null) {
                activeGlassNotice.removeCallbacks(activeGlassNoticeDismissal);
            }
            host.removeView(activeGlassNotice);
        }

        int noticeLayout = getResources().getIdentifier(
                "view_liquid_glass_notice",
                "layout",
                getPackageName()
        );
        if (noticeLayout == 0) return;
        View notice = LayoutInflater.from(this).inflate(noticeLayout, host, false);
        TextView messageView = notice.findViewById(th("tvLiquidGlassMessage"));
        View shine = notice.findViewById(th("liquidGlassShine"));
        messageView.setText(message.trim());

        int bottomInset = 0;
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(host);
        if (insets != null) {
            bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dpToPx(56),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        params.leftMargin = dpToPx(18);
        params.rightMargin = dpToPx(18);
        params.bottomMargin = bottomInset + dpToPx(94);
        notice.setLayoutParams(params);

        notice.setAlpha(0f);
        notice.setScaleX(0.82f);
        notice.setScaleY(0.72f);
        notice.setTranslationY(dpToPx(18));
        host.addView(notice);
        activeGlassNotice = notice;

        notice.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(430L)
                .setInterpolator(new OvershootInterpolator(0.8f))
                .start();

        notice.post(() -> {
            shine.setTranslationX(-dpToPx(86));
            shine.animate()
                    .translationX(notice.getWidth() + dpToPx(24))
                    .setStartDelay(110L)
                    .setDuration(900L)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        });

        Runnable dismiss = () -> {
            if (activeGlassNotice != notice) return;
            notice.animate()
                    .alpha(0f)
                    .scaleX(0.92f)
                    .scaleY(0.86f)
                    .translationY(dpToPx(10))
                    .setDuration(240L)
                    .withEndAction(() -> {
                        if (notice.getParent() == host) host.removeView(notice);
                        if (activeGlassNotice == notice) {
                            activeGlassNotice = null;
                            activeGlassNoticeDismissal = null;
                        }
                    })
                    .start();
        };
        activeGlassNoticeDismissal = dismiss;
        notice.setOnClickListener(v -> dismiss.run());
        notice.postDelayed(dismiss, message.length() > 18 ? 3300L : 2400L);
    }

    /** One visual language for app-owned confirmations; OS permission dialogs remain system-controlled. */
    private void showGlassConfirmation(String title,
                                       String message,
                                       String actionLabel,
                                       Runnable onConfirmed) {
        showGlassConfirmation(title, message, actionLabel, null, onConfirmed);
    }

    private void showGlassConfirmation(String title,
                                       String message,
                                       String actionLabel,
                                       Runnable onCancelled,
                                       Runnable onConfirmed) {
        showGlassConfirmation(
                title, message, "取消", actionLabel, onCancelled, onConfirmed);
    }

    private void showGlassConfirmation(String title,
                                       String message,
                                       String cancelLabel,
                                       String actionLabel,
                                       Runnable onCancelled,
                                       Runnable onConfirmed) {
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_glass_confirm, null, false);
        TextView titleView = content.findViewById(th("tvGlassConfirmTitle"));
        TextView messageView = content.findViewById(th("tvGlassConfirmMessage"));
        Button cancel = content.findViewById(th("btnGlassConfirmCancel"));
        Button confirm = content.findViewById(th("btnGlassConfirmAction"));
        titleView.setText(title);
        messageView.setText(message);
        cancel.setText(cancelLabel);
        confirm.setText(actionLabel);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(content)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(false);
        cancel.setOnClickListener(v -> {
            dialog.dismiss();
            if (onCancelled != null) onCancelled.run();
        });
        confirm.setOnClickListener(v -> {
            confirm.setEnabled(false);
            dialog.dismiss();
            if (onConfirmed != null) onConfirmed.run();
        });
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                dialog.getWindow().setDimAmount(0.52f);
                dialog.getWindow().setLayout(
                        getResources().getDisplayMetrics().widthPixels - dpToPx(36),
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }
            content.setAlpha(0f);
            content.setScaleX(0.92f);
            content.setScaleY(0.92f);
            content.setTranslationY(dpToPx(16));
            content.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(300L)
                    .setInterpolator(new OvershootInterpolator(0.45f))
                    .start();
        });
        dialog.show();
    }

    private void applyTaskCardPalette(View cardView, int surfaceColor) {
        boolean darkSurface = isDarkSurface(surfaceColor);
        int primary = darkSurface ? Color.WHITE : 0xFF242625;
        int secondary = darkSurface ? 0xFFE3E7E5 : 0xFF535A56;

        TextView title = cardView.findViewById(th("tvTaskTitle"));
        TextView time = cardView.findViewById(th("tvTaskTime"));
        TextView priority = cardView.findViewById(th("tvTaskPriority"));
        ImageView clock = cardView.findViewById(th("ivTaskClock"));
        if (title != null) title.setTextColor(primary);
        if (time != null) time.setTextColor(secondary);
        if (clock != null) clock.setColorFilter(secondary);
        if (priority != null) {
            priority.setTextColor(primary);
            priority.setBackgroundResource(darkSurface
                    ? R.drawable.bg_pill_trans_dark
                    : R.drawable.bg_pill_trans_white);
        }
    }

    private void applyTimelineCardPalette(View row, int surfaceColor) {
        boolean darkSurface = isDarkSurface(surfaceColor);
        int primary = darkSurface ? Color.WHITE : 0xFF242625;
        int secondary = darkSurface ? 0xFFE3E7E5 : 0xFF535A56;
        TextView title = row.findViewById(th("tvTimelineTitle"));
        TextView meta = row.findViewById(th("tvTimelineMeta"));
        TextView priority = row.findViewById(th("tvTimelinePriority"));
        if (title != null) title.setTextColor(primary);
        if (meta != null) meta.setTextColor(secondary);
        if (priority != null) {
            priority.setTextColor(primary);
            priority.setBackgroundResource(darkSurface
                    ? R.drawable.bg_pill_trans_dark
                    : R.drawable.bg_pill_trans_white);
        }
    }

    private boolean isDarkSurface(int color) {
        double luminance = (0.2126d * Color.red(color)
                + 0.7152d * Color.green(color)
                + 0.0722d * Color.blue(color)) / 255d;
        return luminance < 0.34d;
    }

    private void loadProfileView() {
        contentContainer.removeAllViews();
        View profileView = LayoutInflater.from(this).inflate(R.layout.layout_profile_view, contentContainer, false);
        contentContainer.addView(profileView);

        TextView tvNickname = profileView.findViewById(th("tvProfileNickname"));
        TextView btnEdit = profileView.findViewById(th("btnEditNickname"));
        TextView tvRole = profileView.findViewById(th("tvProfileRole"));
        View cardAvatarContainer = profileView.findViewById(th("cardProfileAvatarContainer"));
        ImageView ivProfileAvatar = profileView.findViewById(th("ivProfileAvatar"));
        View settings = profileView.findViewById(th("btnProfileSettings"));
        visibleAccountStatusView = null;

        bindProfileIdentity(tvNickname, btnEdit, tvRole);

        if (currentAvatarUri != null && ivProfileAvatar != null) {
            bindUserAvatar(ivProfileAvatar, currentAvatarUri);
        } else if (currentAvatarBitmap != null && ivProfileAvatar != null) {
            bindUserAvatar(ivProfileAvatar, currentAvatarBitmap);
        }

        View.OnClickListener editListener = v -> showEditNicknameDialog(tvNickname);
        tvNickname.setOnClickListener(editListener);
        btnEdit.setOnClickListener(editListener);

        if (cardAvatarContainer != null) {
            cardAvatarContainer.setOnClickListener(v -> openAvatarImagePicker());
        }
        settings.setOnClickListener(v -> showSettingsDialog());

        renderCompletionConstellation(profileView);
        renderProfileTimeline(profileView);
    }

    private void updateAiPrivacyLabel(TextView view) {
        boolean allowed = privacyPreferences.getBoolean(AI_TEXT_CONSENT, false);
        view.setText(allowed ? "已授权" : "未授权");
    }

    private void showSettingsDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null, false);
        View accountRow = view.findViewById(th("settingsAccountRow"));
        TextView accountStatus = view.findViewById(th("tvSettingsAccountStatus"));
        TextView sync = view.findViewById(th("btnSettingsSync"));
        View switchAccountRow = view.findViewById(th("settingsSwitchAccountRow"));
        View logoutRow = view.findViewById(th("settingsLogoutRow"));
        View aiPrivacyRow = view.findViewById(th("settingsAiPrivacyRow"));
        TextView aiStatus = view.findViewById(th("tvSettingsAiStatus"));
        View privacyRow = view.findViewById(th("settingsPrivacyRow"));
        View agreementRow = view.findViewById(th("settingsAgreementRow"));
        View aboutRow = view.findViewById(th("settingsAboutRow"));
        Button close = view.findViewById(th("btnCloseSettings"));

        accountStatus.setText(taskRepository.getAccountLabel() + " · " + latestSyncStatus);
        updateAiPrivacyLabel(aiStatus);
        visibleAccountStatusView = accountStatus;
        FirebaseUser settingsUser = taskRepository.getCurrentUser();
        logoutRow.setVisibility(settingsUser != null && !settingsUser.isAnonymous()
                ? View.VISIBLE : View.GONE);

        Dialog dialog = createSettingsDrawer(view);
        dialog.setOnDismissListener(ignored -> {
            if (visibleAccountStatusView == accountStatus) visibleAccountStatusView = null;
        });
        accountRow.setOnClickListener(v -> {
            dismissSettingsDrawer(dialog, () -> showAccountDialog(accountStatus));
        });
        sync.setOnClickListener(v -> {
            latestSyncStatus = "正在重试本地待同步任务并合并云端数据";
            accountStatus.setText(taskRepository.getAccountLabel() + " · " + latestSyncStatus);
            taskRepository.retryPendingSync();
            taskRepository.forceSyncFromCloud(null);
            taskRepository.refreshUserProfile();
            showLiquidGlassMessage("正在同步账户任务");
        });
        switchAccountRow.setOnClickListener(v ->
                dismissSettingsDrawer(dialog, this::showAccountSwitcherDialog));
        logoutRow.setOnClickListener(v ->
                dismissSettingsDrawer(dialog, this::showLogoutConfirmation));
        aiPrivacyRow.setOnClickListener(v -> toggleAiPrivacyConsent(aiStatus));
        privacyRow.setOnClickListener(v -> {
            dismissSettingsDrawer(dialog, () -> showSettingsInfoDialog(
                    "隐私说明",
                    "图片会先在设备本地完成 OCR，原始图片不会发送给 AI。只有在你明确授权后，识别出的文字才会通过已登录账户和安全代理发送给硅基流动，用于提取事项、时间与地点。\n\n账户 UID、邮箱、昵称、压缩头像副本及待办数据会按 Firebase 用户身份隔离并同步，用于登录后恢复个人资料和任务。你可以随时在设置中撤回 AI 文字分析授权；撤回后仍可使用设备本地规则整理文字。"
            ));
        });
        agreementRow.setOnClickListener(v -> {
            dismissSettingsDrawer(dialog, () -> showSettingsInfoDialog(
                    "用户协议",
                    "AI 与 OCR 生成的内容仅作为待办整理建议，写入前请核对事项、时间和地点。提醒、日历及云同步可能受到网络、系统权限或设备策略影响。\n\n请勿提交违法内容或无权处理的敏感信息。你决定是否保存、编辑或删除提取结果，并对最终创建的待办内容负责。"
            ));
        });
        aboutRow.setOnClickListener(v -> {
            dismissSettingsDrawer(dialog, () -> showSettingsInfoDialog(
                    "关于 SnapTask",
                    "版本 " + BuildConfig.VERSION_NAME
                            + "\n\nSnapTask 将截图与通知整理为可执行待办。OCR 在设备本地完成，AI 在授权后提炼核心信息并辅助安排执行时间。"
            ));
        });
        close.setOnClickListener(v -> dismissSettingsDrawer(dialog, null));
        dialog.show();
    }

    private void showSettingsInfoDialog(String title, String message) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_settings_info, null, false);
        TextView titleView = view.findViewById(th("tvSettingsInfoTitle"));
        TextView messageView = view.findViewById(th("tvSettingsInfoMessage"));
        Button close = view.findViewById(th("btnCloseSettingsInfo"));
        titleView.setText(title);
        messageView.setText(message);
        AlertDialog dialog = createRoundedDialog(view);
        close.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void toggleAiPrivacyConsent(TextView view) {
        boolean allowed = privacyPreferences.getBoolean(AI_TEXT_CONSENT, false);
        if (allowed) {
            showGlassConfirmation(
                    "撤回 AI 文字分析授权？",
                    "撤回后图片仍会在设备本地完成 OCR，但不会再把识别文字发送给 AI，提取结果将改用本地规则。",
                    "撤回授权",
                    () -> {
                        privacyPreferences.edit().putBoolean(AI_TEXT_CONSENT, false).apply();
                        updateAiPrivacyLabel(view);
                        showLiquidGlassMessage("已撤回 AI 文字分析授权");
                    }
            );
        } else {
            showGlassConfirmation(
                    "启用 AI 文字分析？",
                    "图片本身不会上传。仅本地 OCR 识别出的文字会通过安全代理发送，用于提取事项、时间和地点。",
                    "同意启用",
                    () -> {
                        privacyPreferences.edit().putBoolean(AI_TEXT_CONSENT, true).apply();
                        updateAiPrivacyLabel(view);
                        showLiquidGlassMessage("AI 文字分析已启用");
                    }
            );
        }
    }

    private void showAccountDialog(TextView accountStatusOnPage) {
        showAccountDialog(accountStatusOnPage, null, false, false);
    }

    private void showAccountDialog(TextView accountStatusOnPage, String presetEmail,
                                   boolean forceCredentials, boolean existingAccountOnly) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_account_access, null, false);
        TextView status = view.findViewById(th("tvAccountDialogStatus"));
        EditText nickname = view.findViewById(th("etAccountNickname"));
        EditText email = view.findViewById(th("etAccountEmail"));
        EditText password = view.findViewById(th("etAccountPassword"));
        Button create = view.findViewById(th("btnCreateAccount"));
        Button signIn = view.findViewById(th("btnSignInAccount"));
        Button useGuest = view.findViewById(th("btnUseGuestAccount"));
        status.setText("当前：" + taskRepository.getAccountLabel()
                + "\n用户 ID：" + taskRepository.getAccountId()
                + "\n" + latestSyncStatus);
        nickname.setText(userNickname);
        if (presetEmail != null) {
            email.setText(presetEmail);
            email.setSelection(presetEmail.length());
        }

        FirebaseUser current = taskRepository.getCurrentUser();
        if (current != null && !current.isAnonymous() && !forceCredentials) {
            create.setVisibility(View.GONE);
            signIn.setVisibility(View.GONE);
            nickname.setVisibility(View.GONE);
            email.setVisibility(View.GONE);
            password.setVisibility(View.GONE);
            useGuest.setVisibility(View.VISIBLE);
            status.setText("已通过独立账户隔离并同步数据："
                    + taskRepository.getAccountLabel()
                    + "\n用户 ID：" + taskRepository.getAccountId()
                    + "\n" + latestSyncStatus);
        } else if (forceCredentials && existingAccountOnly) {
            nickname.setVisibility(View.GONE);
            create.setVisibility(View.GONE);
            useGuest.setVisibility(View.GONE);
            signIn.setText("登录此账号");
            status.setText("切换到 " + presetEmail + "\n请输入密码完成身份校验");
        } else if (forceCredentials) {
            useGuest.setVisibility(View.GONE);
            status.setText("新增账号\n可以注册新账号，或登录尚未记录在本机的账号");
        }

        AlertDialog dialog = createRoundedDialog(view);
        create.setOnClickListener(v -> {
            String nicknameValue = nickname.getText().toString().trim();
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (nicknameValue.isEmpty()) {
                showLiquidGlassMessage("请输入昵称");
                return;
            }
            if (!isValidAccountInput(emailValue, passwordValue)) return;
            setAccountButtonsEnabled(create, signIn, false);
            status.setText("正在创建并保存账户…");
            taskRepository.registerAccount(emailValue, passwordValue, nicknameValue,
                    accountCallback(dialog, accountStatusOnPage, status, create, signIn));
        });
        signIn.setOnClickListener(v -> {
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (!isValidAccountInput(emailValue, passwordValue)) return;
            setAccountButtonsEnabled(create, signIn, false);
            status.setText("正在登录并合并云端任务…");
            taskRepository.signInExistingAccount(emailValue, passwordValue,
                    accountCallback(dialog, accountStatusOnPage, status, create, signIn));
        });
        useGuest.setOnClickListener(v -> showGlassConfirmation(
                "退出当前账户？",
                "已登录账户的本地任务会保留在独立空间，不会被删除或带入新的访客账户。",
                "退出并切换",
                () -> {
                    status.setText("正在创建独立访客空间…");
                    taskRepository.switchToGuestAccount(
                            accountCallback(dialog, accountStatusOnPage, status, create, signIn));
                }
        ));
        dialog.show();
    }

    private void showAccountSwitcherDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_account_switcher, null, false);
        LinearLayout container = view.findViewById(th("accountHistoryContainer"));
        Button add = view.findViewById(th("btnAddAccount"));
        Button close = view.findViewById(th("btnCloseAccountSwitcher"));
        AlertDialog dialog = createRoundedDialog(view);
        String activeUid = taskRepository.getAccountId();
        List<TaskRepository.AccountRecord> history = taskRepository.getAccountHistory();

        if (history.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("本机暂无已登录账号");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setTextSize(12f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dpToPx(18), 0, dpToPx(18));
            container.addView(empty);
        } else {
            for (TaskRepository.AccountRecord record : history) {
                View item = LayoutInflater.from(this)
                        .inflate(R.layout.item_account_history, container, false);
                TextView name = item.findViewById(th("tvAccountHistoryName"));
                TextView email = item.findViewById(th("tvAccountHistoryEmail"));
                TextView current = item.findViewById(th("tvAccountHistoryCurrent"));
                View arrow = item.findViewById(th("ivAccountHistoryArrow"));
                name.setText(record.getNickname().isEmpty()
                        ? record.getEmail() : record.getNickname());
                email.setText(record.getEmail());
                boolean isCurrent = record.getUserId().equals(activeUid);
                current.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
                arrow.setVisibility(isCurrent ? View.GONE : View.VISIBLE);
                item.setOnClickListener(v -> {
                    if (isCurrent) {
                        dialog.dismiss();
                        return;
                    }
                    dialog.dismiss();
                    showAccountDialog(null, record.getEmail(), true, true);
                });
                container.addView(item);
            }
        }

        add.setOnClickListener(v -> {
            dialog.dismiss();
            showAccountDialog(null, "", true, false);
        });
        close.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void showLogoutConfirmation() {
        showGlassConfirmation(
                "退出当前账号？",
                "账号会保留在本机的切换列表中，密码不会保存。原账号的本地及云端任务不会删除。",
                "退出登录",
                () -> taskRepository.switchToGuestAccount(new TaskRepository.AccountCallback() {
                    @Override
                    public void onSuccess(FirebaseUser user) {
                        runOnUiThread(() -> {
                            latestSyncStatus = "已退出登录，当前为独立访客空间";
                            refreshAfterAccountChanged();
                            showLiquidGlassMessage("已退出登录");
                        });
                    }

                    @Override
                    public void onFailure(Throwable error) {
                        runOnUiThread(() -> showLiquidGlassMessage(
                                "退出失败：" + friendlyAccountError(error)));
                    }
                })
        );
    }

    private void refreshAfterAccountChanged() {
        updateTaskFilterChips();
        updateAppChrome();
        if (currentTab == TAB_CALENDAR) loadCalendarView();
        else if (currentTab == TAB_PROFILE) loadProfileView();
        else loadTaskListView();
    }

    private TaskRepository.AccountCallback accountCallback(AlertDialog dialog,
                                                           TextView pageStatus,
                                                           TextView dialogStatus,
                                                           Button create,
                                                           Button signIn) {
        return new TaskRepository.AccountCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                String label = taskRepository.getAccountLabel();
                latestSyncStatus = "账户已连接，等待增量同步";
                if (pageStatus != null) pageStatus.setText(label + "\n" + latestSyncStatus);
                dialog.dismiss();
                showLiquidGlassMessage("账户已连接：" + label);
                taskRepository.retryPendingSync();
                refreshAfterAccountChanged();
            }

            @Override
            public void onFailure(Throwable error) {
                dialogStatus.setText("操作失败：" + friendlyAccountError(error));
                setAccountButtonsEnabled(create, signIn, true);
            }
        };
    }

    private boolean isValidAccountInput(String email, String password) {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showLiquidGlassMessage("请输入有效邮箱地址");
            return false;
        }
        if (password == null || password.length() < 6) {
            showLiquidGlassMessage("密码至少需要 6 位");
            return false;
        }
        return true;
    }

    private void setAccountButtonsEnabled(Button create, Button signIn, boolean enabled) {
        create.setEnabled(enabled);
        signIn.setEnabled(enabled);
        create.setAlpha(enabled ? 1f : 0.55f);
        signIn.setAlpha(enabled ? 1f : 0.55f);
    }

    private String friendlyAccountError(Throwable error) {
        String message = error == null ? "未知错误" : error.getMessage();
        if (message == null || message.trim().isEmpty()) return "请检查网络和 Firebase Auth 配置";
        if (message.contains("already in use") || message.contains("already exists")) {
            return "邮箱已注册，请选择“登录已有账户”";
        }
        if (message.contains("password") || message.contains("credential")) {
            return "邮箱或密码不正确";
        }
        return message.length() > 80 ? message.substring(0, 80) : message;
    }

    private void renderCompletionConstellation(View profileView) {
        TaskConstellationView constellation = profileView.findViewById(th("taskConstellationView"));
        if (constellation == null) return;
        List<TaskEntity> completedTasks = new ArrayList<>();
        List<TaskEntity> allTasks = taskRepository.loadAllTasks();
        if (allTasks != null) {
            for (TaskEntity task : allTasks) {
                if (isTaskCompleted(task)) completedTasks.add(task);
            }
        }
        Collections.sort(completedTasks, (first, second) -> Long.compare(first.getId(), second.getId()));
        constellation.setCompletedTasks(completedTasks);
    }

    /**
     * Renders a real, top-to-bottom timeline from tasks whose endpoint is today.
     * Deadline-only tasks therefore appear on their actual due date.
     */
    private void renderProfileTimeline(View profileView) {
        LinearLayout timelineContainer = profileView.findViewById(th("profileTimelineContainer"));
        TextView todayDate = profileView.findViewById(th("tvProfileTodayDate"));
        if (timelineContainer == null) return;

        Calendar today = Calendar.getInstance();
        if (todayDate != null) {
            SimpleDateFormat dateFormat = new SimpleDateFormat("M月d日 EEEE", Locale.CHINA);
            todayDate.setText(dateFormat.format(today.getTime()));
        }

        List<TaskEntity> todayTasks = new ArrayList<>();
        List<TaskEntity> allTasks = taskRepository.loadAllTasks();
        if (allTasks != null) {
            for (TaskEntity task : allTasks) {
                if (isTaskForToday(task, today)) {
                    todayTasks.add(task);
                }
            }
        }

        Collections.sort(todayTasks, (first, second) -> {
            int byTime = Integer.compare(getTimelineMinutes(first.getEndTime()), getTimelineMinutes(second.getEndTime()));
            return byTime != 0 ? byTime : Long.compare(first.getId(), second.getId());
        });

        timelineContainer.removeAllViews();
        if (todayTasks.isEmpty()) {
            addEmptyTimelineRow(timelineContainer);
            return;
        }

        for (int index = 0; index < todayTasks.size(); index++) {
            TaskEntity task = todayTasks.get(index);
            View row = LayoutInflater.from(this).inflate(R.layout.item_profile_timeline_task, timelineContainer, false);
            TextView time = row.findViewById(th("tvTimelineTime"));
            TextView title = row.findViewById(th("tvTimelineTitle"));
            TextView meta = row.findViewById(th("tvTimelineMeta"));
            TextView priority = row.findViewById(th("tvTimelinePriority"));
            CardView card = row.findViewById(th("cardTimelineTask"));

            time.setText(getTimelineTimeLabel(task.getEndTime()));
            title.setText(task.getTitle() == null || task.getTitle().trim().isEmpty()
                    ? "未命名待办"
                    : task.getTitle().trim());
            meta.setText(buildTimelineMeta(task));
            priority.setText(getTimelineStatusLabel(task.getStatus()));

            int selectedColor = morandiColors[index % morandiColors.length];
            card.setCardBackgroundColor(selectedColor);
            applyTimelineCardPalette(row, selectedColor);
            card.setContentDescription(time.getText() + "，" + title.getText() + "，" + meta.getText());
            card.setOnClickListener(v -> loadTaskDetailView(task, selectedColor));

            timelineContainer.addView(row);
        }
    }

    private void addEmptyTimelineRow(LinearLayout timelineContainer) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_profile_timeline_task, timelineContainer, false);
        TextView time = row.findViewById(th("tvTimelineTime"));
        TextView title = row.findViewById(th("tvTimelineTitle"));
        TextView meta = row.findViewById(th("tvTimelineMeta"));
        TextView priority = row.findViewById(th("tvTimelinePriority"));
        View dot = row.findViewById(th("viewTimelineDot"));
        CardView card = row.findViewById(th("cardTimelineTask"));

        time.setText("今日");
        title.setText(R.string.today_no_tasks);
        title.setTextColor(ContextCompat.getColor(this, R.color.text_dark));
        meta.setText(R.string.today_no_tasks_hint);
        meta.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        priority.setVisibility(View.GONE);
        dot.setBackgroundResource(R.drawable.bg_circle_grey_solid);
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.card_surface_light));
        card.setClickable(false);
        card.setFocusable(false);
        card.setContentDescription(getString(R.string.today_no_tasks) + "，" + getString(R.string.today_no_tasks_hint));

        timelineContainer.addView(row);
    }

    private boolean isTaskForToday(TaskEntity task, Calendar today) {
        if (task == null) return false;
        String status = task.getStatus();
        if (status != null && ("COMPLETED".equalsIgnoreCase(status.trim()) || status.contains("已完成"))) {
            return false;
        }
        return matchesTaskCalendarDay(
                task,
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );
    }

    private int getTimelineMinutes(String deadline) {
        if (deadline == null) return Integer.MAX_VALUE;
        Matcher matcher = Pattern.compile("(?i)(\\d{1,2})[.:：]\\s*(\\d{2})\\s*(AM|PM)?").matcher(deadline);
        if (!matcher.find()) return Integer.MAX_VALUE;

        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        String meridiem = matcher.group(3);
        if (meridiem != null) {
            if ("PM".equalsIgnoreCase(meridiem) && hour < 12) hour += 12;
            if ("AM".equalsIgnoreCase(meridiem) && hour == 12) hour = 0;
        } else {
            String prefix = deadline.substring(0, matcher.start());
            if ((prefix.contains("下午") || prefix.contains("晚上") || prefix.contains("傍晚")) && hour < 12) {
                hour += 12;
            } else if (prefix.contains("上午") && hour == 12) {
                hour = 0;
            }
        }
        if (hour > 23 || minute > 59) return Integer.MAX_VALUE;
        return hour * 60 + minute;
    }

    private String getTimelineTimeLabel(String deadline) {
        int minutes = getTimelineMinutes(deadline);
        if (minutes == Integer.MAX_VALUE) return "待定";
        return String.format(Locale.CHINA, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private String buildTimelineMeta(TaskEntity task) {
        String location = task.getLocation();
        String timeText = getTaskDisplayTime(task);
        if (location == null || location.trim().isEmpty() || "未指定地点".equals(location.trim())) {
            return timeText;
        }
        return timeText + " · " + location.trim();
    }

    private String getTaskDisplayTime(TaskEntity task) {
        if (task == null) return "时间待定";
        String displayTime = task.getDisplayTime();
        return displayTime == null || displayTime.trim().isEmpty()
                ? "时间待定"
                : displayTime.trim();
    }

    private void applyEditedTaskTime(TaskEntity task, String editedEndTime) {
        task.setDeadline(editedEndTime);
        task.setEndTime(editedEndTime);
        if (editedEndTime == null || editedEndTime.trim().isEmpty()) {
            task.setTimeType(TaskEntity.TIME_TYPE_UNKNOWN);
            task.setStartTime("");
            task.setDisplayTime("");
        } else if (TaskEntity.TIME_TYPE_DEADLINE.equals(task.getTimeType())) {
            if (task.getStartTime() == null || task.getStartTime().trim().isEmpty()) {
                task.setStartTime(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                        .format(Calendar.getInstance().getTime()));
            }
            task.setDisplayTime("现在 → " + editedEndTime.trim() + " 截止");
        } else if (TaskEntity.TIME_TYPE_RANGE.equals(task.getTimeType())) {
            String startTime = task.getStartTime();
            task.setDisplayTime(startTime == null || startTime.trim().isEmpty()
                    ? editedEndTime.trim()
                    : startTime.trim() + " → " + editedEndTime.trim());
        } else {
            task.setTimeType(TaskEntity.TIME_TYPE_POINT);
            task.setStartTime(editedEndTime.trim());
            task.setDisplayTime(editedEndTime.trim());
        }
    }

    private String getTimelineStatusLabel(String status) {
        if (status == null || status.trim().isEmpty() || "TODO".equalsIgnoreCase(status.trim())) return "待办";
        if ("PENDING_CONFIRMATION".equalsIgnoreCase(status.trim())) return "待确认";
        return status.trim();
    }

    private void showEditNicknameDialog(TextView tvNickname) {
        if (!hasRegisteredAccount()) {
            showAccountDialog(null);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        View dialogView = inflater.inflate(R.layout.dialog_edit_nickname, null);

        EditText etNewNickname = dialogView.findViewById(th("etNewNickname"));
        Button btnCancel = dialogView.findViewById(th("btnCancel"));
        Button btnSave = dialogView.findViewById(th("btnSave"));

        etNewNickname.setText(userNickname);
        etNewNickname.setSelection(userNickname.length());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            String newName = etNewNickname.getText().toString().trim();
            if (!newName.isEmpty()) {
                userNickname = newName;
                taskRepository.updateUserProfile(userNickname, null);
                tvNickname.setText(userNickname);
                showLiquidGlassMessage("昵称已更新为 " + userNickname);
            }
            dialog.dismiss();
        });

        dialog.show();
    }

    private boolean hasRegisteredAccount() {
        FirebaseUser user = taskRepository == null ? null : taskRepository.getCurrentUser();
        return user != null && !user.isAnonymous();
    }

    private void bindProfileIdentity(TextView nickname, TextView editAction, TextView role) {
        boolean registered = hasRegisteredAccount();
        if (nickname != null) {
            nickname.setText(registered && userNickname != null && !userNickname.trim().isEmpty()
                    ? userNickname.trim()
                    : getString(R.string.profile_logged_out));
        }
        if (editAction != null) {
            editAction.setText(registered
                    ? getString(R.string.edit_nickname)
                    : getString(R.string.profile_account_action));
        }
        if (role != null) {
            role.setText(registered
                    ? getString(R.string.profile_default_role)
                    : getString(R.string.profile_logged_out_hint));
        }
    }

    private void processTaskImage(Uri imageUri) {
        ViewGroup root = (ViewGroup) findViewById(R.id.main);
        View loadingOverlay = LayoutInflater.from(this).inflate(R.layout.view_liquid_glass_scan, root, false);
        loadingOverlay.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        TextView loadingStatus = loadingOverlay.findViewById(th("tvScanStatus"));
        View glassBar = loadingOverlay.findViewById(th("glassBar"));
        loadingStatus.setText("正在读取图片并识别文字…");
        root.addView(loadingOverlay);
        loadingOverlay.bringToFront();

        ObjectAnimator scanAnimator = ObjectAnimator.ofFloat(glassBar, "translationY", 0f, 1200f, 0f);
        scanAnimator.setDuration(1800L);
        scanAnimator.setRepeatCount(ObjectAnimator.INFINITE);
        scanAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        scanAnimator.start();

        final Bitmap sourceBitmap;
        try {
            sourceBitmap = loadScaledBitmap(imageUri, 2200);
        } catch (IOException exception) {
            scanAnimator.cancel();
            root.removeView(loadingOverlay);
            showLiquidGlassMessage("无法读取所选图片，请重新选择");
            return;
        }

        InputImage inputImage = InputImage.fromBitmap(sourceBitmap, 0);
        TextRecognizer recognizer = TextRecognition.getClient(
                new ChineseTextRecognizerOptions.Builder().build()
        );
        recognizer.process(inputImage)
                .addOnSuccessListener(result -> {
                    recognizer.close();
                    scanAnimator.cancel();
                    if (loadingOverlay.getParent() != null) root.removeView(loadingOverlay);

                    String recognizedText = result.getText() == null ? "" : result.getText().trim();
                    if (recognizedText.isEmpty()) {
                        sourceBitmap.recycle();
                        showLiquidGlassMessage("未识别到清晰文字，请尝试更清晰的截图");
                        return;
                    }

                    ExtractedTaskInfo fallbackInfo = extractTaskInfo(recognizedText);
                    if (privacyPreferences.getBoolean(AI_TEXT_CONSENT, false)) {
                        showOcrHighlightPreview(
                                sourceBitmap, result, fallbackInfo, recognizedText, true, imageUri);
                    } else {
                        showGlassConfirmation(
                                "允许 AI 分析文字？",
                                "图片本身不会上传。设备只会把本地 OCR 识别出的文字，通过已登录账户和安全代理发送给 AI，用于提取事项、时间和地点。你也可以拒绝并继续使用本地解析。",
                                "同意并继续",
                                () -> showOcrHighlightPreview(
                                        sourceBitmap, result, fallbackInfo, recognizedText, false, imageUri),
                                () -> {
                                    privacyPreferences.edit().putBoolean(AI_TEXT_CONSENT, true).apply();
                                    showOcrHighlightPreview(
                                            sourceBitmap, result, fallbackInfo, recognizedText, true, imageUri);
                                }
                        );
                    }
                })
                .addOnFailureListener(error -> {
                    recognizer.close();
                    scanAnimator.cancel();
                    if (loadingOverlay.getParent() != null) root.removeView(loadingOverlay);
                    sourceBitmap.recycle();
                    showLiquidGlassMessage("文字识别失败，请重新选择图片");
                });
    }

    private Bitmap loadScaledBitmap(Uri imageUri, int maxDimension) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = getContentResolver().openInputStream(imageUri)) {
            if (stream == null) throw new IOException("Image stream is unavailable");
            BitmapFactory.decodeStream(stream, null, bounds);
        }

        int sampleSize = 1;
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream stream = getContentResolver().openInputStream(imageUri)) {
            if (stream == null) throw new IOException("Image stream is unavailable");
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            if (bitmap == null) throw new IOException("Image decoding failed");
            return bitmap;
        }
    }

    private void askWhetherToDeleteSourceImage(Uri sourceImageUri) {
        showGlassConfirmation(
                "清理原截图？",
                "待办已经创建成功。是否删除刚才选择的原截图以释放相册空间？删除后无法从本应用恢复，系统可能会再次要求确认。",
                "保留图片",
                "删除图片",
                () -> showLiquidGlassMessage("已保留原截图"),
                () -> requestSourceImageDeletion(sourceImageUri)
        );
    }

    private void requestSourceImageDeletion(Uri sourceImageUri) {
        if (sourceImageUri == null || !"content".equalsIgnoreCase(sourceImageUri.getScheme())) {
            showLiquidGlassMessage("该图片来源不支持由应用删除");
            return;
        }
        Uri deletableUri = resolveMediaStoreImageUri(sourceImageUri);
        if (isLocalDownloadsUri(sourceImageUri)) {
            tryDownloadsImageDeletion(sourceImageUri);
            return;
        }
        if (!MediaStore.AUTHORITY.equals(deletableUri.getAuthority())) {
            showLiquidGlassMessage("所选图片不属于本机相册或 Downloads，已保留原文件");
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                PendingIntent request = MediaStore.createDeleteRequest(
                        getContentResolver(),
                        Collections.singletonList(deletableUri)
                );
                launchImageDeleteApproval(request, sourceImageUri);
                return;
            } catch (IllegalArgumentException error) {
                // Some document providers do not expose a direct MediaStore item URI.
                // Fall through to a direct MediaStore delete attempt.
            }
        }
        tryDirectImageDeletion(sourceImageUri, deletableUri);
    }

    private Uri resolveMediaStoreImageUri(Uri sourceImageUri) {
        try {
            if (DocumentsContract.isDocumentUri(this, sourceImageUri)
                    && "com.android.providers.media.documents"
                    .equals(sourceImageUri.getAuthority())) {
                String documentId = DocumentsContract.getDocumentId(sourceImageUri);
                String[] parts = documentId.split(":", 2);
                if (parts.length == 2 && "image".equalsIgnoreCase(parts[0])) {
                    return ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            Long.parseLong(parts[1])
                    );
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Keep the original provider URI and let it handle deletion.
        }
        return sourceImageUri;
    }

    private boolean isLocalDownloadsUri(Uri sourceImageUri) {
        String authority = sourceImageUri == null ? null : sourceImageUri.getAuthority();
        return "com.android.providers.downloads.documents".equals(authority)
                || "downloads".equals(authority);
    }

    private void tryDownloadsImageDeletion(Uri sourceImageUri) {
        try {
            boolean deleted;
            if (DocumentsContract.isDocumentUri(this, sourceImageUri)) {
                deleted = DocumentsContract.deleteDocument(
                        getContentResolver(), sourceImageUri);
            } else {
                deleted = getContentResolver().delete(sourceImageUri, null, null) > 0;
            }
            showLiquidGlassMessage(deleted
                    ? "原截图已从 Downloads 删除"
                    : "未能删除图片，原图已保留");
        } catch (RecoverableSecurityException recoverable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                launchImageDeleteApproval(
                        recoverable.getUserAction().getActionIntent(),
                        sourceImageUri
                );
            } else {
                showLiquidGlassMessage("系统未授予删除权限，原图已保留");
            }
        } catch (SecurityException | IOException | IllegalArgumentException error) {
            showLiquidGlassMessage("系统未授予 Downloads 删除权限，原图已保留");
        }
    }

    private void tryDirectImageDeletion(Uri sourceImageUri, Uri deletableUri) {
        try {
            boolean deleted = getContentResolver().delete(deletableUri, null, null) > 0;
            showLiquidGlassMessage(deleted ? "原截图已从相册删除" : "未能删除图片，原图已保留");
        } catch (RecoverableSecurityException recoverable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                launchImageDeleteApproval(
                        recoverable.getUserAction().getActionIntent(),
                        sourceImageUri
                );
            } else {
                showLiquidGlassMessage("系统未授予删除权限，原图已保留");
            }
        } catch (SecurityException | IllegalArgumentException error) {
            showLiquidGlassMessage("系统未授予删除权限，原图已保留");
        }
    }

    private void launchImageDeleteApproval(PendingIntent request, Uri sourceImageUri) {
        try {
            pendingDeleteImageUri = sourceImageUri;
            deleteImageLauncher.launch(
                    new IntentSenderRequest.Builder(request.getIntentSender()).build()
            );
        } catch (RuntimeException error) {
            pendingDeleteImageUri = null;
            showLiquidGlassMessage("无法打开系统删除确认，原图已保留");
        }
    }

    private List<OcrHighlightView.Region> buildOcrRegions(Text result, ExtractedTaskInfo info) {
        List<OcrHighlightView.Region> regions = new ArrayList<>();
        boolean eventRegionFound = false;

        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect bounds = line.getBoundingBox();
                if (bounds == null) continue;

                String lineText = line.getText() == null ? "" : line.getText().trim();
                int type = classifyOcrLine(lineText, info, eventRegionFound);
                if (type == OcrHighlightView.TYPE_EVENT) eventRegionFound = true;
                regions.add(new OcrHighlightView.Region(bounds, type));
            }
        }
        return regions;
    }

    private int classifyOcrLine(String lineText, ExtractedTaskInfo info, boolean eventRegionFound) {
        String compact = compactText(lineText);
        if (compact.isEmpty()) return OcrHighlightView.TYPE_NORMAL;

        if (matchesEvidence(compact, info.timeEvidence)) {
            return OcrHighlightView.TYPE_TIME;
        }
        if (matchesEvidence(compact, info.locationEvidence)) {
            return OcrHighlightView.TYPE_LOCATION;
        }
        if (matchesEvidence(compact, info.eventEvidence)) {
            return OcrHighlightView.TYPE_EVENT;
        }

        if (containsAny(compact, "活动时间", "时间：", "时间:", "日期：", "日期:", "截止时间")) {
            return OcrHighlightView.TYPE_TIME;
        }
        if (containsAny(compact, "活动地点", "地点：", "地点:", "地址：", "地址:", "位置：", "位置:")) {
            return OcrHighlightView.TYPE_LOCATION;
        }
        if (containsAny(compact, "活动内容", "活动主题", "事件概述", "事项：", "事项:", "主题：", "主题:")) {
            return OcrHighlightView.TYPE_EVENT;
        }

        String compactTitle = compactText(info.title);
        if (!eventRegionFound && compact.length() >= 4 && compactTitle.length() >= 4
                && (compact.contains(compactTitle) || compactTitle.contains(compact))) {
            return OcrHighlightView.TYPE_EVENT;
        }
        String compactTime = compactText(info.endTime);
        if (compact.length() >= 4 && compactTime.length() >= 4
                && (compact.contains(compactTime) || compactTime.contains(compact))) {
            return OcrHighlightView.TYPE_TIME;
        }
        String compactLocation = compactText(info.location);
        if (!"未识别到地点".equals(info.location) && compact.length() >= 4 && compactLocation.length() >= 4
                && (compact.contains(compactLocation) || compactLocation.contains(compact))) {
            return OcrHighlightView.TYPE_LOCATION;
        }
        return OcrHighlightView.TYPE_NORMAL;
    }

    private boolean matchesEvidence(String compactLine, String evidence) {
        String compactEvidence = compactText(evidence);
        if (compactLine.length() < 3 || compactEvidence.length() < 3) return false;
        return compactLine.contains(compactEvidence) || compactEvidence.contains(compactLine);
    }

    private void showOcrHighlightPreview(Bitmap bitmap,
                                         Text ocrResult,
                                         ExtractedTaskInfo fallbackInfo,
                                         String recognizedText,
                                         boolean allowAi,
                                         Uri sourceImageUri) {
        ViewGroup root = (ViewGroup) findViewById(R.id.main);
        View preview = LayoutInflater.from(this).inflate(R.layout.view_ocr_highlight_scan, root, false);
        preview.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        ImageView sourceImage = preview.findViewById(th("ivOcrSourceImage"));
        OcrHighlightView highlightView = preview.findViewById(th("ocrHighlightView"));
        TextView stage = preview.findViewById(th("tvOcrStage"));
        View close = preview.findViewById(th("btnCloseOcrPreview"));
        View imageCard = preview.findViewById(th("cardOcrImage"));
        View controls = preview.findViewById(th("layoutOcrControls"));

        sourceImage.setImageBitmap(bitmap);
        highlightView.setResult(bitmap, buildOcrRegions(ocrResult, fallbackInfo));
        preview.setAlpha(0f);
        imageCard.setScaleX(1.035f);
        imageCard.setScaleY(1.035f);
        root.addView(preview);
        preview.bringToFront();
        preview.animate().alpha(1f).setDuration(260L).start();
        imageCard.animate().scaleX(1f).scaleY(1f).setDuration(360L)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();

        final class ScanCoordinator {
            ExtractedTaskInfo resolvedInfo = fallbackInfo;
            List<ExtractedTaskInfo> resolvedInfos = Collections.singletonList(fallbackInfo);
            boolean scanFinished;
            boolean analysisFinished;
            boolean evidenceRevealFinished;
            boolean transitionStarted;
            boolean cancelled;
            boolean usedAi;

            void onScanFinished() {
                scanFinished = true;
                continueWhenReady();
            }

            void onAiFinished(List<ExtractedTaskInfo> analyzedInfos, boolean aiResult) {
                if (cancelled || analysisFinished || preview.getParent() == null) return;
                resolvedInfos = analyzedInfos == null || analyzedInfos.isEmpty()
                        ? Collections.singletonList(fallbackInfo) : analyzedInfos;
                resolvedInfo = resolvedInfos.get(0);
                usedAi = aiResult;
                analysisFinished = true;
                highlightView.updateRegions(buildOcrRegions(ocrResult, resolvedInfo));
                setAnimatedText(stage, aiResult
                        ? "AI 已锁定核心信息，正在逐项标注…"
                        : "正在逐项标注核心信息…");
                highlightView.startEvidenceRevealAnimation(() -> {
                    evidenceRevealFinished = true;
                    continueWhenReady();
                });
            }

            void continueWhenReady() {
                if (cancelled || transitionStarted || !scanFinished || !analysisFinished
                        || !evidenceRevealFinished
                        || preview.getParent() == null) return;
                transitionStarted = true;
                setAnimatedText(stage, usedAi
                        ? "AI 已锁定核心信息，正在聚合…"
                        : "已锁定核心信息，正在聚合…");
                preview.postDelayed(() -> highlightView.startConsolidationAnimation(() -> {
                    if (preview.getParent() == null) return;
                    transitionOcrToReview(
                            root,
                            preview,
                            sourceImage,
                            bitmap,
                            imageCard,
                            controls,
                            close,
                            stage,
                            resolvedInfos,
                            recognizedText,
                            sourceImageUri
                    );
                }), 260L);
            }
        }

        ScanCoordinator coordinator = new ScanCoordinator();

        preview.postDelayed(() -> {
            if (!coordinator.analysisFinished && preview.getParent() != null) {
                setAnimatedText(stage, "光影正在逐行读取全部文字…");
            }
        }, 900L);
        preview.postDelayed(() -> {
            if (!coordinator.analysisFinished && preview.getParent() != null) {
                setAnimatedText(stage, "AI 正在理解事项、时间与地点…");
            }
        }, 1900L);

        if (allowAi) {
            aiTaskAnalyzer.analyze(recognizedText, new AiTaskAnalyzer.Callback() {
                @Override
                public void onSuccess(AiTaskAnalyzer.AnalysisResult result) {
                    coordinator.onAiFinished(mergeAiTaskInfos(result, fallbackInfo), true);
                }

                @Override
                public void onFailure(Throwable error) {
                    String message = friendlyAiError(error);
                    setAnimatedText(stage, message);
                    showLiquidGlassMessage(message);
                    coordinator.onAiFinished(Collections.singletonList(fallbackInfo), false);
                }
            });
            preview.postDelayed(() -> {
                if (!coordinator.analysisFinished) {
                    String message = "AI 响应超时，本次使用本地解析";
                    setAnimatedText(stage, message);
                    showLiquidGlassMessage(message);
                    coordinator.onAiFinished(Collections.singletonList(fallbackInfo), false);
                }
            }, AI_ANALYSIS_TIMEOUT_MS);
        } else {
            setAnimatedText(stage, "使用设备本地规则整理关键信息");
            coordinator.onAiFinished(Collections.singletonList(fallbackInfo), false);
        }

        close.setOnClickListener(v -> {
            coordinator.cancelled = true;
            if (preview.getParent() != null) root.removeView(preview);
            if (!bitmap.isRecycled()) bitmap.recycle();
        });

        highlightView.startRevealAnimation(coordinator::onScanFinished);
    }

    private ExtractedTaskInfo mergeAiTaskInfo(AiTaskAnalyzer.Result aiResult,
                                              ExtractedTaskInfo fallback) {
        boolean aiHasTime = !TaskEntity.TIME_TYPE_UNKNOWN.equals(aiResult.timeType)
                && aiResult.endTime != null
                && !aiResult.endTime.trim().isEmpty();
        String location = "未识别到地点".equals(aiResult.location) ? fallback.location : aiResult.location;
        return new ExtractedTaskInfo(
                aiResult.title,
                aiHasTime ? aiResult.timeType : fallback.timeType,
                aiHasTime ? aiResult.startTime : fallback.startTime,
                aiHasTime ? aiResult.endTime : fallback.endTime,
                aiHasTime ? aiResult.displayTime : fallback.displayTime,
                location,
                fallback.owner,
                aiResult.priority,
                aiResult.estimatedDurationMinutes,
                aiResult.difficulty,
                aiResult.recommendedStartTime,
                aiResult.recommendedEndTime,
                aiResult.feasibility,
                aiResult.riskReason,
                aiResult.submissionEmail,
                aiResult.emailEvidence,
                aiResult.eventEvidence,
                aiHasTime ? aiResult.timeEvidence : fallback.timeEvidence,
                "未识别到地点".equals(aiResult.location) ? fallback.locationEvidence : aiResult.locationEvidence,
                aiResult.eventConfidence,
                aiHasTime ? aiResult.timeConfidence : fallback.timeConfidence,
                "未识别到地点".equals(aiResult.location)
                        ? fallback.locationConfidence : aiResult.locationConfidence,
                true
        );
    }

    private List<ExtractedTaskInfo> mergeAiTaskInfos(AiTaskAnalyzer.AnalysisResult analysis,
                                                     ExtractedTaskInfo fallback) {
        if (analysis == null || analysis.tasks == null || analysis.tasks.isEmpty()) {
            return Collections.singletonList(fallback);
        }
        List<ExtractedTaskInfo> results = new ArrayList<>();
        for (AiTaskAnalyzer.Result task : analysis.tasks) {
            results.add(mergeAiTaskInfo(task, fallback));
        }
        return results;
    }

    private void transitionOcrToReview(ViewGroup root,
                                       View preview,
                                       ImageView sourceImage,
                                       Bitmap bitmap,
                                       View imageCard,
                                       View controls,
                                       View close,
                                       TextView stage,
                                       List<ExtractedTaskInfo> infos,
                                       String recognizedText,
                                       Uri sourceImageUri) {
        if (preview.getParent() == null) return;
        close.setEnabled(false);
        setAnimatedText(stage, "正在生成结构化任务…");

        imageCard.animate()
                .scaleX(0.78f)
                .scaleY(0.78f)
                .translationY(-dpToPx(28))
                .alpha(0.12f)
                .setDuration(440L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .start();
        controls.animate().translationY(dpToPx(16)).alpha(0f).setDuration(240L).start();
        close.animate().alpha(0f).setDuration(160L).start();

        preview.postDelayed(() -> {
            if (preview.getParent() == null) return;
            showExtractedTaskReview(infos, recognizedText, sourceImageUri);
            preview.animate()
                    .alpha(0f)
                    .setStartDelay(100L)
                    .setDuration(360L)
                    .withEndAction(() -> {
                        if (preview.getParent() != null) root.removeView(preview);
                        sourceImage.setImageDrawable(null);
                        if (!bitmap.isRecycled()) bitmap.recycle();
                    })
                    .start();
        }, 120L);
    }

    private void setAnimatedText(TextView textView, String text) {
        textView.animate()
                .alpha(0f)
                .translationY(-dpToPx(4))
                .setDuration(100L)
                .withEndAction(() -> {
                    textView.setText(text);
                    textView.setTranslationY(dpToPx(4));
                    textView.animate().alpha(1f).translationY(0f).setDuration(160L).start();
                })
                .start();
    }

    private boolean containsAny(String text, String... candidates) {
        for (String candidate : candidates) {
            if (text.contains(candidate)) return true;
        }
        return false;
    }

    private String compactText(String text) {
        if (text == null) return "";
        return text.replaceAll("[\\s【】（）()，,。.!！—_\\-]", "");
    }

    private void showImportDialog() {
        showImportDialog("");
    }

    private void showImportDialog(String initialText) {
        LayoutInflater inflater = LayoutInflater.from(this);
        View dialogView = inflater.inflate(R.layout.dialog_import_notice, null);

        EditText etNoticeContent = dialogView.findViewById(th("etNoticeContent"));
        Button btnPasteClipboard = dialogView.findViewById(th("btnPasteClipboard"));
        Button btnPickImageImport = dialogView.findViewById(th("btnPickImageImport"));
        Button btnStartScan = dialogView.findViewById(th("btnStartScan"));
        if (initialText != null && !initialText.trim().isEmpty()) {
            etNoticeContent.setText(initialText.trim());
            etNoticeContent.setSelection(etNoticeContent.length());
        }

        btnPasteClipboard.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip()) {
                ClipData clip = clipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence text = clip.getItemAt(0).getText();
                    if (text != null && text.length() > 0) {
                        etNoticeContent.setText(text);
                        showLiquidGlassMessage("已从剪贴板粘贴内容");
                    } else {
                        showLiquidGlassMessage("已读取剪贴板内容");
                    }
                }
            } else {
                showLiquidGlassMessage("剪贴板中没有文本内容");
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        btnPickImageImport.setOnClickListener(v -> {
            dialog.dismiss();
            openTaskImagePicker();
        });

        btnStartScan.setOnClickListener(v -> {
            String noticeText = etNoticeContent.getText().toString().trim();
            if (noticeText.isEmpty()) {
                showLiquidGlassMessage("请先粘贴通知文字或选择一张截图");
                return;
            }
            dialog.dismiss();
            startTextAnalysisWithConsent(noticeText);
        });

        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                dialog.getWindow().setDimAmount(0.56f);
                dialog.getWindow().setLayout(
                        getResources().getDisplayMetrics().widthPixels - dpToPx(20),
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }
            dialogView.setAlpha(0f);
            dialogView.setScaleX(0.94f);
            dialogView.setScaleY(0.94f);
            dialogView.setTranslationY(dpToPx(18));
            dialogView.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(320L)
                    .setInterpolator(new OvershootInterpolator(0.48f))
                    .start();
        });
        dialog.show();
    }

    private void startTextAnalysisWithConsent(String noticeText) {
        if (privacyPreferences.getBoolean(AI_TEXT_CONSENT, false)) {
            startLiquidGlassScanAnimation(noticeText, true);
            return;
        }
        showGlassConfirmation(
                "允许 AI 分析文字？",
                "通知文字会通过已登录账户和安全代理发送给 AI，只用于提取事项、时间和地点。拒绝后仍可使用本地规则完成整理。",
                "同意并继续",
                () -> startLiquidGlassScanAnimation(noticeText, false),
                () -> {
                    privacyPreferences.edit().putBoolean(AI_TEXT_CONSENT, true).apply();
                    startLiquidGlassScanAnimation(noticeText, true);
                }
        );
    }

    private void startLiquidGlassScanAnimation(String noticeText, boolean allowAi) {
        LayoutInflater inflater = LayoutInflater.from(this);
        View scanOverlay = inflater.inflate(R.layout.view_liquid_glass_scan, null);
        
        ViewGroup root = (ViewGroup) findViewById(R.id.main);
        root.addView(scanOverlay);

        View glassBar = scanOverlay.findViewById(th("glassBar"));
        TextView tvScanStatus = scanOverlay.findViewById(th("tvScanStatus"));

        tvScanStatus.setText("正在读取原始内容");

        ObjectAnimator animator = ObjectAnimator.ofFloat(glassBar, "translationY", 0f, 1200f, 0f);
        animator.setDuration(2500);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());

        ExtractedTaskInfo fallback = extractTaskInfo(noticeText);
        @SuppressWarnings("unchecked")
        List<ExtractedTaskInfo>[] resolved = new List[]{Collections.singletonList(fallback)};
        boolean[] animationFinished = {false};
        boolean[] analysisFinished = {!allowAi};
        boolean[] resultShown = {false};
        Runnable[] finishWhenReady = new Runnable[1];
        finishWhenReady[0] = () -> {
            if (resultShown[0] || !animationFinished[0] || !analysisFinished[0]) return;
            resultShown[0] = true;
            if (scanOverlay.getParent() != null) root.removeView(scanOverlay);
            showExtractedTaskReview(resolved[0], noticeText, null);
        };

        if (allowAi) {
            aiTaskAnalyzer.analyze(noticeText, new AiTaskAnalyzer.Callback() {
                @Override
                public void onSuccess(AiTaskAnalyzer.AnalysisResult result) {
                    resolved[0] = mergeAiTaskInfos(result, fallback);
                    analysisFinished[0] = true;
                    finishWhenReady[0].run();
                }

                @Override
                public void onFailure(Throwable error) {
                    analysisFinished[0] = true;
                    String message = friendlyAiError(error);
                    setAnimatedText(tvScanStatus, message);
                    showLiquidGlassMessage(message);
                    finishWhenReady[0].run();
                }
            });
            scanOverlay.postDelayed(() -> {
                if (!analysisFinished[0]) {
                    analysisFinished[0] = true;
                    String message = "AI 响应超时，本次使用本地解析";
                    setAnimatedText(tvScanStatus, message);
                    showLiquidGlassMessage(message);
                    finishWhenReady[0].run();
                }
            }, AI_ANALYSIS_TIMEOUT_MS);
        }

        scanOverlay.postDelayed(() -> setAnimatedText(tvScanStatus, "光影扫描 · 定位关键文字"), 800);
        scanOverlay.postDelayed(() -> setAnimatedText(tvScanStatus, "AI 分析 · 整理事项、时间与地点"), 1600);
        scanOverlay.postDelayed(() -> setAnimatedText(tvScanStatus, "关键信息已完成汇合"), 2300);

        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                animationFinished[0] = true;
                if (allowAi && !analysisFinished[0]) {
                    setAnimatedText(tvScanStatus, "AI 正在完成最后的语义整理…");
                }
                finishWhenReady[0].run();
            }
        });

        animator.start();
    }

    private static final class ExtractedTaskInfo {
        final String title;
        final String timeType;
        final String startTime;
        final String endTime;
        final String displayTime;
        final String location;
        final String owner;
        final String priority;
        final int estimatedDurationMinutes;
        final String difficulty;
        final String recommendedStartTime;
        final String recommendedEndTime;
        final String scheduleStatus;
        final String scheduleReason;
        final String submissionEmail;
        final String emailEvidence;
        final String eventEvidence;
        final String timeEvidence;
        final String locationEvidence;
        final float eventConfidence;
        final float timeConfidence;
        final float locationConfidence;
        final boolean aiEnhanced;

        ExtractedTaskInfo(String title,
                          String timeType,
                          String startTime,
                          String endTime,
                          String displayTime,
                          String location,
                          String owner,
                          String priority,
                          int estimatedDurationMinutes,
                          String difficulty,
                          String recommendedStartTime,
                          String recommendedEndTime,
                          String scheduleStatus,
                          String scheduleReason,
                          String submissionEmail,
                          String emailEvidence,
                          String eventEvidence,
                          String timeEvidence,
                          String locationEvidence,
                          float eventConfidence,
                          float timeConfidence,
                          float locationConfidence,
                          boolean aiEnhanced) {
            this.title = title;
            this.timeType = timeType;
            this.startTime = startTime;
            this.endTime = endTime;
            this.displayTime = displayTime;
            this.location = location;
            this.owner = owner;
            this.priority = priority;
            this.estimatedDurationMinutes = estimatedDurationMinutes;
            this.difficulty = difficulty;
            this.recommendedStartTime = recommendedStartTime;
            this.recommendedEndTime = recommendedEndTime;
            this.scheduleStatus = scheduleStatus;
            this.scheduleReason = scheduleReason;
            this.submissionEmail = submissionEmail;
            this.emailEvidence = emailEvidence;
            this.eventEvidence = eventEvidence;
            this.timeEvidence = timeEvidence;
            this.locationEvidence = locationEvidence;
            this.eventConfidence = eventConfidence;
            this.timeConfidence = timeConfidence;
            this.locationConfidence = locationConfidence;
            this.aiEnhanced = aiEnhanced;
        }
    }

    private ExtractedTaskInfo extractTaskInfo(String noticeText) {
        String extractedTitle = "未命名活动";
        String extractedLocation = "未识别到地点";
        String extractedTime = "未识别到时间";
        String extractedOwner = userNickname;
        String extractedPriority = "Medium Priority";
        String submissionEmail = "";
        String emailEvidence = "";

        Matcher titleMatcher = Pattern.compile("【([^】]+)】").matcher(noticeText);
        if (titleMatcher.find()) {
            extractedTitle = titleMatcher.group(1)
                    .replaceAll("[-—_]{1,2}\\s*(?:转发|通知)$", "")
                    .trim();
        } else {
            Matcher eventMatcher = Pattern.compile("(?:活动)?(?:内容|主题|事项|事件概述)\\s*[:：]\\s*([^\\n\\r]+)").matcher(noticeText);
            if (eventMatcher.find()) {
                extractedTitle = eventMatcher.group(1).trim();
            } else {
                for (String line : noticeText.split("[\\n\\r]+")) {
                    String candidate = line.trim();
                    if (!candidate.isEmpty()) {
                        extractedTitle = candidate;
                        break;
                    }
                }
            }
        }

        Matcher locationMatcher = Pattern.compile(
                "(?:活动)?(?:地点|地址|位置)\\s*[:：]\\s*([^\\n\\r]+)"
        ).matcher(noticeText);
        if (locationMatcher.find()) extractedLocation = locationMatcher.group(1).trim();

        Matcher timeMatcher = Pattern.compile(
                "(?:活动)?(?:时间|日期|时段|截止(?:时间)?)\\s*[:：]\\s*([^\\n\\r]+)"
        ).matcher(noticeText);
        if (timeMatcher.find()) {
            extractedTime = timeMatcher.group(1).trim();
        } else {
            Matcher deadlineMatcher = Pattern.compile(
                    "(?:截止|截至)(?:时间|日期)?\\s*[:：]?\\s*([^\\n\\r]+)"
            ).matcher(noticeText);
            if (deadlineMatcher.find()) extractedTime = deadlineMatcher.group(1).trim();
        }

        Matcher ownerMatcher = Pattern.compile(
                "(?:主讲人|责任人|负责人|讲师)\\s*[:：]\\s*([^\\n\\r]+)"
        ).matcher(noticeText);
        if (ownerMatcher.find()) extractedOwner = ownerMatcher.group(1).trim();

        Matcher emailMatcher = Pattern.compile(
                "(?i)(?:接收|提交|发送|邮箱|email|e-mail)[^\\n\\r]{0,30}?" +
                        "([A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,})"
        ).matcher(noticeText);
        if (emailMatcher.find()) {
            submissionEmail = emailMatcher.group(1).toLowerCase(Locale.ROOT);
            emailEvidence = emailMatcher.group(0).trim();
        }

        if (containsAny(noticeText, "紧急", "立刻", "学分", "必修")) {
            extractedPriority = "High Priority";
        } else if (containsAny(noticeText, "不急", "低优先级")) {
            extractedPriority = "Low Priority";
        }

        String timeType = inferLocalTimeType(noticeText, extractedTime);
        String startTime = "";
        String endTime = "";
        String displayTime = "未识别到时间";
        if (TaskEntity.TIME_TYPE_DEADLINE.equals(timeType)) {
            startTime = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                    .format(Calendar.getInstance().getTime());
            endTime = extractedTime;
            displayTime = "现在 → " + extractedTime + " 截止";
        } else if (!TaskEntity.TIME_TYPE_UNKNOWN.equals(timeType)) {
            startTime = extractedTime;
            endTime = extractedTime;
            displayTime = extractedTime;
        }

        return new ExtractedTaskInfo(
                limitTaskTitle(extractedTitle),
                timeType,
                startTime,
                endTime,
                displayTime,
                extractedLocation,
                extractedOwner,
                extractedPriority,
                60,
                "medium",
                "",
                "",
                TaskEntity.SCHEDULE_UNSCHEDULED,
                "等待自动排程",
                submissionEmail,
                emailEvidence,
                extractedTitle,
                extractedTime,
                extractedLocation,
                0.55f,
                "未识别到时间".equals(extractedTime) ? 0.2f : 0.5f,
                "未识别到地点".equals(extractedLocation) ? 0.2f : 0.5f,
                false
        );
    }

    private String inferLocalTimeType(String noticeText, String extractedTime) {
        if (extractedTime == null || extractedTime.trim().isEmpty()
                || "未识别到时间".equals(extractedTime)) {
            return TaskEntity.TIME_TYPE_UNKNOWN;
        }
        if (containsAny(noticeText, "截止", "截至", "前提交", "前完成", "报名截止")) {
            return TaskEntity.TIME_TYPE_DEADLINE;
        }
        if (containsAny(extractedTime, "至", "到", "—", "~", "～")
                || Pattern.compile("\\d\\s*-\\s*\\d").matcher(extractedTime).find()) {
            return TaskEntity.TIME_TYPE_RANGE;
        }
        return TaskEntity.TIME_TYPE_POINT;
    }

    private String friendlyAiError(Throwable error) {
        String raw = error == null || error.getMessage() == null
                ? "" : error.getMessage().toLowerCase(Locale.ROOT);
        if (raw.contains("尚未配置 ai_proxy_url")) {
            return "AI 代理地址未配置，本次使用本地解析";
        }
        if (raw.contains("账户尚未就绪") || raw.contains("访问令牌")
                || raw.contains("http 401")) {
            return "AI 登录校验失败，本次使用本地解析";
        }
        if (raw.contains("http 429")) {
            return "AI 请求过于频繁，请稍后再试";
        }
        if (raw.contains("http 502") || raw.contains("upstream")) {
            return "AI 模型服务暂不可用，本次使用本地解析";
        }
        if (raw.contains("http 503") || raw.contains("service_not_configured")) {
            return "AI 云端配置尚未就绪，本次使用本地解析";
        }
        if (raw.contains("http 504") || raw.contains("upstream_timeout")
                || raw.contains("timed out") || raw.contains("timeout")) {
            return "AI 模型响应超时，本次使用本地解析";
        }
        if (raw.contains("http 422") || raw.contains("no_actionable_task")) {
            return "AI 未识别到明确待办，本次使用本地解析";
        }
        return "AI 连接失败，本次使用本地解析";
    }

    private String limitTaskTitle(String title) {
        if (title == null) return "未命名活动";
        String cleaned = title.replaceAll("[\\r\\n]+", " ").trim();
        int codePointCount = cleaned.codePointCount(0, cleaned.length());
        if (codePointCount <= 20) return cleaned;
        return cleaned.substring(0, cleaned.offsetByCodePoints(0, 20));
    }

    private void showExtractedTaskResult(String noticeText) {
        showExtractedTaskReview(extractTaskInfo(noticeText), noticeText);
    }

    private void showExtractedTaskReview(ExtractedTaskInfo info, String sourceText) {
        showExtractedTaskReview(info, sourceText, null);
    }

    private void showExtractedTaskReview(ExtractedTaskInfo info,
                                         String sourceText,
                                         Uri sourceImageUri) {
        showExtractedTaskReview(Collections.singletonList(info), sourceText, sourceImageUri);
    }

    private void showExtractedTaskReview(List<ExtractedTaskInfo> infos,
                                         String sourceText,
                                         Uri sourceImageUri) {
        List<ExtractedTaskInfo> safeInfos = infos == null || infos.isEmpty()
                ? Collections.singletonList(extractTaskInfo(sourceText))
                : new ArrayList<>(infos);
        ViewGroup root = (ViewGroup) findViewById(R.id.main);
        View overlay = LayoutInflater.from(this).inflate(R.layout.view_task_review_overlay, root, false);
        overlay.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        View panel = overlay.findViewById(th("reviewCardPanel"));
        View header = overlay.findViewById(th("reviewHeader"));
        View eventCard = overlay.findViewById(th("reviewEventCard"));
        View timeCard = overlay.findViewById(th("reviewTimeCard"));
        View locationCard = overlay.findViewById(th("reviewLocationCard"));
        View planCard = overlay.findViewById(th("reviewPlanCard"));
        View hint = overlay.findViewById(th("reviewHint"));
        View actions = overlay.findViewById(th("reviewActions"));
        TextView event = overlay.findViewById(th("tvReviewEvent"));
        TextView subtitle = overlay.findViewById(th("tvReviewSubtitle"));
        TextView time = overlay.findViewById(th("tvReviewTime"));
        TextView location = overlay.findViewById(th("tvReviewLocation"));
        TextView owner = overlay.findViewById(th("tvReviewOwner"));
        TextView priority = overlay.findViewById(th("tvReviewPriority"));
        TextView plan = overlay.findViewById(th("tvReviewPlan"));
        TextView risk = overlay.findViewById(th("tvReviewRisk"));
        TextView email = overlay.findViewById(th("tvReviewEmail"));
        TextView batchSummary = overlay.findViewById(th("tvReviewBatchSummary"));
        TextView eventEvidence = overlay.findViewById(th("tvReviewEventEvidence"));
        TextView timeEvidence = overlay.findViewById(th("tvReviewTimeEvidence"));
        TextView locationEvidence = overlay.findViewById(th("tvReviewLocationEvidence"));
        View edit = overlay.findViewById(th("btnReviewEdit"));
        Button cancel = overlay.findViewById(th("btnReviewCancel"));
        Button add = overlay.findViewById(th("btnReviewAdd"));

        List<ExtractedTaskInfo> currentInfos = new ArrayList<>(safeInfos);
        Runnable bindInfo = () -> {
            bindReviewInfo(
                    currentInfos.get(0), event, subtitle, time, location, owner, priority,
                    plan, risk, email, eventEvidence, timeEvidence, locationEvidence);
            bindBatchSummary(currentInfos, batchSummary, subtitle, add, edit);
        };
        bindInfo.run();

        ViewGroup.LayoutParams panelParams = panel.getLayoutParams();
        panelParams.width = Math.min(
                getResources().getDisplayMetrics().widthPixels - dpToPx(20),
                dpToPx(480)
        );
        panel.setLayoutParams(panelParams);

        overlay.setAlpha(0f);
        panel.setAlpha(1f);
        header.setAlpha(0f);
        header.setTranslationY(-dpToPx(10));
        hint.setAlpha(0f);
        actions.setAlpha(0f);
        actions.setTranslationY(dpToPx(14));
        prepareSummaryCard(eventCard, event);
        prepareSummaryCard(timeCard, time);
        prepareSummaryCard(locationCard, location);
        prepareSummaryCard(planCard, plan);
        root.addView(overlay);
        overlay.bringToFront();

        overlay.animate().alpha(1f).setDuration(240L).start();
        header.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(50L)
                .setDuration(260L)
                .start();
        animateSummaryCard(eventCard, event, 90L);
        animateSummaryCard(timeCard, time, 190L);
        animateSummaryCard(locationCard, location, 290L);
        animateSummaryCard(planCard, plan, 390L);
        hint.animate().alpha(1f).setStartDelay(620L).setDuration(220L).start();
        actions.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(670L)
                .setDuration(280L)
                .start();

        cancel.setOnClickListener(v -> dismissReviewOverlay(root, overlay, panel, null));
        edit.setOnClickListener(v -> showReviewCorrectionDialog(
                currentInfos.get(0),
                sourceText,
                corrected -> {
                    currentInfos.set(0, corrected);
                    bindInfo.run();
                    showLiquidGlassMessage("提取结果已按你的修正更新");
                }
        ));
        add.setOnClickListener(v -> {
            add.setEnabled(false);
            cancel.setEnabled(false);
            for (ExtractedTaskInfo selected : currentInfos) {
                taskRepository.saveExtractedTask(buildTaskEntity(selected, sourceText));
            }
            requestNotificationPermissionIfNeeded();
            add.setText(currentInfos.size() > 1
                    ? "已创建 " + currentInfos.size() + " 项  ✓" : "已添加  ✓");
            add.setTextColor(ContextCompat.getColor(this, R.color.text_dark));
            add.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.accent_lime)
            ));
            panel.animate().scaleX(1.018f).scaleY(1.018f).setDuration(150L)
                    .withEndAction(() -> panel.animate().scaleX(1f).scaleY(1f).setDuration(150L).start())
                    .start();

            overlay.postDelayed(() -> dismissReviewOverlay(root, overlay, panel, () -> {
                currentTab = TAB_HOME;
                taskFilterMode = FILTER_PROGRESS;
                updateTaskFilterChips();
                updateAppChrome();
                resetNavToCenter();
                loadTaskListView();
                if (sourceImageUri != null) {
                    findViewById(R.id.main).postDelayed(
                            () -> askWhetherToDeleteSourceImage(sourceImageUri),
                            260L
                    );
                } else {
                    showLiquidGlassMessage(currentInfos.size() > 1
                            ? "已创建 " + currentInfos.size() + " 个待办"
                            : "已添加至待办");
                }
            }), 520L);
        });
    }

    private void bindBatchSummary(List<ExtractedTaskInfo> infos,
                                  TextView summary,
                                  TextView subtitle,
                                  Button add,
                                  View edit) {
        if (infos.size() <= 1) {
            summary.setVisibility(View.GONE);
            edit.setVisibility(View.VISIBLE);
            add.setText("添加至待办  →");
            return;
        }
        StringBuilder text = new StringBuilder("识别到 ")
                .append(infos.size()).append(" 个独立待办，将一次创建：\n");
        for (int i = 0; i < infos.size(); i++) {
            ExtractedTaskInfo item = infos.get(i);
            text.append(i + 1).append(". ").append(item.title)
                    .append("\n   ").append(item.displayTime);
            if (!"未识别到地点".equals(item.location)) {
                text.append(" · ").append(item.location);
            }
            if (i < infos.size() - 1) text.append('\n');
        }
        summary.setText(text.toString());
        summary.setVisibility(View.VISIBLE);
        subtitle.setText("AI 已拆分 " + infos.size() + " 个任务");
        edit.setVisibility(View.GONE);
        add.setText("创建 " + infos.size() + " 个待办  →");
    }

    private TaskEntity buildTaskEntity(ExtractedTaskInfo selected, String sourceText) {
        TaskEntity task = new TaskEntity();
        task.setTitle(selected.title);
        task.setDetailContent(sourceText);
        task.setLocation("未识别到地点".equals(selected.location) ? "未指定地点" : selected.location);
        task.setTimeType(selected.timeType);
        task.setStartTime(selected.startTime);
        task.setEndTime(selected.endTime);
        task.setDisplayTime(selected.displayTime);
        task.setDeadline(TaskEntity.TIME_TYPE_UNKNOWN.equals(selected.timeType) ? "" : selected.endTime);
        task.setOwner(selected.owner);
        task.setStatus("TODO");
        task.setPriority(selected.priority);
        task.setEstimatedDurationMinutes(selected.estimatedDurationMinutes);
        task.setDifficulty(selected.difficulty);
        task.setRecommendedStartTime(selected.recommendedStartTime);
        task.setRecommendedEndTime(selected.recommendedEndTime);
        task.setScheduleStatus(selected.scheduleStatus);
        task.setScheduleReason(selected.scheduleReason);
        task.setSubmissionEmail(selected.submissionEmail);
        task.setAutoScheduled(true);
        task.setAiInferred(selected.aiEnhanced);
        task.setEvidenceSnippet(sourceText);
        task.setEventConfidence(selected.eventConfidence);
        task.setTimeConfidence(selected.timeConfidence);
        task.setLocationConfidence(selected.locationConfidence);
        task.setRepeatRule(TaskEntity.REPEAT_NONE);
        task.setReminderOffsets("1440");
        return task;
    }

    private void bindReviewInfo(ExtractedTaskInfo info,
                                TextView event,
                                TextView subtitle,
                                TextView time,
                                TextView location,
                                TextView owner,
                                TextView priority,
                                TextView plan,
                                TextView risk,
                                TextView email,
                                TextView eventEvidence,
                                TextView timeEvidence,
                                TextView locationEvidence) {
        event.setText(info.title);
        subtitle.setText(info.aiEnhanced
                ? "AI 智能提取完成"
                : "本地规则提取 · AI 未参与");
        time.setText(info.displayTime);
        location.setText(info.location);
        owner.setText("负责人 · " + info.owner);
        priority.setText(getReviewPriorityLabel(info.priority));
        String recommended = info.recommendedStartTime == null || info.recommendedStartTime.trim().isEmpty()
                ? "保存后将结合全部任务自动排程"
                : info.recommendedStartTime + " → " + info.recommendedEndTime;
        plan.setText("预计 " + formatDuration(info.estimatedDurationMinutes)
                + " · " + getDifficultyLabel(info.difficulty) + "\n建议 " + recommended);
        risk.setText(getScheduleStatusLabel(info.scheduleStatus) + " · "
                + (info.scheduleReason == null || info.scheduleReason.trim().isEmpty()
                ? "将根据截止时间与任务量持续评估" : info.scheduleReason));
        if (info.submissionEmail == null || info.submissionEmail.trim().isEmpty()) {
            email.setVisibility(View.GONE);
        } else {
            email.setVisibility(View.VISIBLE);
            email.setText("重要：提交至 " + info.submissionEmail);
        }
        eventEvidence.setText(buildEvidenceLabel(info.eventEvidence, info.eventConfidence));
        timeEvidence.setText(buildEvidenceLabel(info.timeEvidence, info.timeConfidence));
        locationEvidence.setText(buildEvidenceLabel(info.locationEvidence, info.locationConfidence));
    }

    private String buildEvidenceLabel(String evidence, float confidence) {
        String source = evidence == null || evidence.trim().isEmpty() ? "无直接原文依据" : "依据：" + evidence.trim();
        return source + "  ·  可信度 " + Math.round(confidence * 100f) + "%";
    }

    private String formatDuration(int minutes) {
        int safe = Math.max(15, minutes);
        if (safe < 60) return safe + " 分钟";
        int hours = safe / 60;
        int remainder = safe % 60;
        return remainder == 0 ? hours + " 小时" : hours + " 小时 " + remainder + " 分钟";
    }

    private String getDifficultyLabel(String difficulty) {
        if ("hard".equalsIgnoreCase(difficulty)) return "高难度";
        if ("easy".equalsIgnoreCase(difficulty)) return "低难度";
        return "中等难度";
    }

    private String getScheduleStatusLabel(String status) {
        if (TaskEntity.SCHEDULE_EXPIRED.equals(status) || "expired".equals(status)) return "已过期";
        if (TaskEntity.SCHEDULE_IMPOSSIBLE.equals(status) || "impossible".equals(status)) return "无法按时完成";
        if (TaskEntity.SCHEDULE_AT_RISK.equals(status) || "at_risk".equals(status)) return "存在延期风险";
        if (TaskEntity.SCHEDULE_FIXED.equals(status)) return "固定时间";
        if (TaskEntity.SCHEDULE_SCHEDULED.equals(status) || "feasible".equals(status)) return "预计可按时完成";
        return "待自动排程";
    }

    private interface CorrectionCallback {
        void onCorrected(ExtractedTaskInfo corrected);
    }

    private void showReviewCorrectionDialog(ExtractedTaskInfo source,
                                            String sourceText,
                                            CorrectionCallback callback) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_review_correction, null, false);
        EditText title = view.findViewById(th("etCorrectionTitle"));
        EditText time = view.findViewById(th("etCorrectionTime"));
        EditText location = view.findViewById(th("etCorrectionLocation"));
        Button save = view.findViewById(th("btnSaveCorrection"));
        title.setText(source.title);
        time.setText(source.endTime == null || source.endTime.trim().isEmpty()
                ? source.displayTime : source.endTime);
        location.setText(source.location);

        AlertDialog dialog = createRoundedDialog(view);
        save.setOnClickListener(v -> {
            String correctedTitle = limitTaskTitle(title.getText().toString().trim());
            String correctedTime = time.getText().toString().trim();
            String correctedLocation = location.getText().toString().trim();
            String timeType = correctedTime.isEmpty()
                    ? TaskEntity.TIME_TYPE_UNKNOWN
                    : (TaskEntity.TIME_TYPE_UNKNOWN.equals(source.timeType)
                    ? inferLocalTimeType(sourceText, correctedTime) : source.timeType);
            String startTime = source.startTime;
            String endTime = correctedTime;
            String displayTime = correctedTime;
            if (TaskEntity.TIME_TYPE_DEADLINE.equals(timeType)) {
                startTime = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                        .format(Calendar.getInstance().getTime());
                displayTime = "现在 → " + correctedTime + " 截止";
            } else if (TaskEntity.TIME_TYPE_UNKNOWN.equals(timeType)) {
                startTime = "";
                endTime = "";
                displayTime = "未识别到时间";
            }
            ExtractedTaskInfo corrected = new ExtractedTaskInfo(
                    correctedTitle.isEmpty() ? source.title : correctedTitle,
                    timeType,
                    startTime,
                    endTime,
                    displayTime,
                    correctedLocation.isEmpty() ? "未识别到地点" : correctedLocation,
                    source.owner,
                    source.priority,
                    source.estimatedDurationMinutes,
                    source.difficulty,
                    source.recommendedStartTime,
                    source.recommendedEndTime,
                    source.scheduleStatus,
                    source.scheduleReason,
                    source.submissionEmail,
                    source.emailEvidence,
                    source.eventEvidence,
                    source.timeEvidence,
                    source.locationEvidence,
                    1f,
                    correctedTime.isEmpty() ? source.timeConfidence : 1f,
                    correctedLocation.isEmpty() ? source.locationConfidence : 1f,
                    source.aiEnhanced
            );
            dialog.dismiss();
            if (callback != null) callback.onCorrected(corrected);
        });
        dialog.show();
    }

    private void prepareSummaryCard(View card, TextView keyText) {
        card.setAlpha(0f);
        card.setScaleX(0.08f);
        card.setScaleY(0.08f);
        keyText.setAlpha(0f);
        keyText.setScaleX(0.72f);
        keyText.setScaleY(0.72f);
    }

    private void animateSummaryCard(View card, TextView keyText, long startDelay) {
        card.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(startDelay)
                .setDuration(430L)
                .setInterpolator(new OvershootInterpolator(0.82f))
                .start();
        keyText.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(startDelay + 125L)
                .setDuration(330L)
                .setInterpolator(new OvershootInterpolator(0.55f))
                .start();
    }

    private void dismissReviewOverlay(ViewGroup root, View overlay, View panel, Runnable afterDismissed) {
        panel.animate()
                .alpha(0f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .translationY(dpToPx(28))
                .setDuration(230L)
                .start();
        overlay.animate()
                .alpha(0f)
                .setStartDelay(70L)
                .setDuration(250L)
                .withEndAction(() -> {
                    if (overlay.getParent() != null) root.removeView(overlay);
                    if (afterDismissed != null) afterDismissed.run();
                })
                .start();
    }

    private String getReviewPriorityLabel(String priority) {
        if (priority == null) return "中优先级";
        if (priority.contains("High") || priority.contains("高") || priority.contains("紧急")) return "高优先级";
        if (priority.contains("Low") || priority.contains("低")) return "低优先级";
        return "中优先级";
    }

    private void applyInterlockingCardShape(View cardView,
                                            CardView cardContainer,
                                            int color,
                                            int index,
                                            int totalCount) {
        boolean hasTopRecess = index % 2 == 1;
        NotchedCardDrawable.EdgeStyle edgeStyle = hasTopRecess
                ? NotchedCardDrawable.EdgeStyle.TOP_RECESS
                : NotchedCardDrawable.EdgeStyle.BOTTOM_TAB;

        cardContainer.setCardBackgroundColor(ContextCompat.getColor(this, android.R.color.transparent));
        cardContainer.setBackground(new NotchedCardDrawable(color, dpToPx(24), edgeStyle));
        cardContainer.setClipToOutline(false);

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) cardView.getLayoutParams();
        params.height = dpToPx(164);
        // A visible breathing gap keeps the paired contours legible without looking glued together.
        params.topMargin = index == 0 ? 0 : dpToPx(6);
        params.bottomMargin = index == totalCount - 1 ? dpToPx(6) : 0;
        cardView.setLayoutParams(params);
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private int th(String name) {
        return getResources().getIdentifier(name, "id", getPackageName());
    }
}
