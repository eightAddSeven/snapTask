package com.example.myapplication.ai;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.myapplication.BuildConfig;
import com.example.myapplication.data.entity.TaskEntity;
import com.example.myapplication.data.repository.TaskRepository;

import org.json.JSONException;
import org.json.JSONArray;
import org.json.JSONObject;

import com.google.firebase.auth.FirebaseUser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Calls the authenticated first-party proxy; provider credentials never enter the APK. */
public final class AiTaskAnalyzer {

    private static final String TAG = "AiTaskAnalyzer";
    private static final ExecutorService REQUEST_EXECUTOR = Executors.newSingleThreadExecutor();

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final TaskRepository taskRepository;

    public AiTaskAnalyzer(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public interface Callback {
        void onSuccess(AnalysisResult result);

        void onFailure(Throwable error);
    }

    public static final class AnalysisResult {
        public final List<Result> tasks;

        AnalysisResult(List<Result> tasks) {
            this.tasks = Collections.unmodifiableList(new ArrayList<>(tasks));
        }
    }

    public static final class Result {
        public final String title;
        public final String timeType;
        public final String startTime;
        public final String endTime;
        public final String displayTime;
        public final String location;
        public final int estimatedDurationMinutes;
        public final String difficulty;
        public final String priority;
        public final String recommendedStartTime;
        public final String recommendedEndTime;
        public final String feasibility;
        public final String riskReason;
        public final String submissionEmail;
        public final String emailEvidence;
        public final String eventEvidence;
        public final String timeEvidence;
        public final String locationEvidence;
        public final float eventConfidence;
        public final float timeConfidence;
        public final float locationConfidence;

        Result(String title,
               String timeType,
               String startTime,
               String endTime,
               String displayTime,
               String location,
               int estimatedDurationMinutes,
               String difficulty,
               String priority,
               String recommendedStartTime,
               String recommendedEndTime,
               String feasibility,
               String riskReason,
               String submissionEmail,
               String emailEvidence,
               String eventEvidence,
               String timeEvidence,
               String locationEvidence,
               float eventConfidence,
               float timeConfidence,
               float locationConfidence) {
            this.title = title;
            this.timeType = timeType;
            this.startTime = startTime;
            this.endTime = endTime;
            this.displayTime = displayTime;
            this.location = location;
            this.estimatedDurationMinutes = estimatedDurationMinutes;
            this.difficulty = difficulty;
            this.priority = priority;
            this.recommendedStartTime = recommendedStartTime;
            this.recommendedEndTime = recommendedEndTime;
            this.feasibility = feasibility;
            this.riskReason = riskReason;
            this.submissionEmail = submissionEmail;
            this.emailEvidence = emailEvidence;
            this.eventEvidence = eventEvidence;
            this.timeEvidence = timeEvidence;
            this.locationEvidence = locationEvidence;
            this.eventConfidence = eventConfidence;
            this.timeConfidence = timeConfidence;
            this.locationConfidence = locationConfidence;
        }
    }

    public void analyze(String recognizedText, Callback callback) {
        if (BuildConfig.AI_PROXY_URL == null || BuildConfig.AI_PROXY_URL.trim().isEmpty()) {
            dispatchFailure(callback, new IllegalStateException("尚未配置 AI_PROXY_URL"));
            return;
        }
        if (recognizedText == null || recognizedText.trim().isEmpty()) {
            dispatchFailure(callback, new IllegalArgumentException("OCR 文本为空"));
            return;
        }

        taskRepository.ensureIdentity(new TaskRepository.AccountCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                requestFreshToken(user, recognizedText.trim(), callback);
            }

            @Override
            public void onFailure(Throwable error) {
                dispatchFailure(callback, error);
            }
        });
    }

    private void requestFreshToken(FirebaseUser user,
                                   String recognizedText,
                                   Callback callback) {
        if (user == null) {
            dispatchFailure(callback, new IllegalStateException("云端账户尚未就绪"));
            return;
        }
        // Always refresh before a paid AI request. This avoids sending an expired token
        // restored from disk after a long-running emulator or account transition.
        user.getIdToken(true)
                .addOnSuccessListener(tokenResult -> REQUEST_EXECUTOR.execute(() -> {
                    try {
                        String token = tokenResult.getToken();
                        if (token == null || token.trim().isEmpty()) {
                            throw new IllegalStateException("无法取得安全访问令牌");
                        }
                        AnalysisResult result = requestAnalysis(recognizedText, token);
                        mainHandler.post(() -> callback.onSuccess(result));
                    } catch (Throwable error) {
                        Log.w(TAG, "AI analysis request failed", error);
                        dispatchFailure(callback, error);
                    }
                }))
                .addOnFailureListener(error -> {
                    Log.w(TAG, "Unable to refresh Firebase token", error);
                    dispatchFailure(callback, error);
                });
    }

    private AnalysisResult requestAnalysis(String recognizedText, String firebaseToken) throws IOException, JSONException {
        String currentDateTime = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm EEEE", Locale.CHINA
        ).format(new Date());
        HttpURLConnection connection = (HttpURLConnection) new URL(BuildConfig.AI_PROXY_URL.trim()).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(15_000);
        // The proxy may retry once with the fast fallback model. Leave room for network
        // overhead beyond its combined 24-second model budget.
        connection.setReadTimeout(35_000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + firebaseToken);

        JSONObject body = new JSONObject()
                .put("recognizedText", recognizedText)
                .put("currentDateTime", currentDateTime)
                .put("timeZone", "Asia/Shanghai");
        try (OutputStreamWriter writer = new OutputStreamWriter(
                connection.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write(body.toString());
        }

        int statusCode = connection.getResponseCode();
        InputStream responseStream = statusCode >= 200 && statusCode < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
        String responseBody = readFully(responseStream);
        connection.disconnect();

        if (statusCode < 200 || statusCode >= 300) {
            throw new IOException("AI proxy HTTP " + statusCode + ": " + compactError(responseBody));
        }
        return parseResponse(responseBody, currentDateTime);
    }

    private AnalysisResult parseResponse(String responseBody,
                                         String currentDateTime) throws JSONException {
        JSONObject response = new JSONObject(responseBody);
        JSONArray taskArray = response.optJSONArray("tasks");
        List<Result> tasks = new ArrayList<>();
        if (taskArray != null) {
            for (int i = 0; i < taskArray.length() && tasks.size() < 12; i++) {
                JSONObject task = taskArray.optJSONObject(i);
                if (task == null) continue;
                try {
                    tasks.add(parseTask(task, currentDateTime));
                } catch (JSONException ignored) {
                    // Keep valid siblings when one model item is incomplete.
                }
            }
        }
        if (tasks.isEmpty()) {
            JSONObject legacyTask = response.optJSONObject("result");
            if (legacyTask == null) legacyTask = response;
            tasks.add(parseTask(legacyTask, currentDateTime));
        }
        return new AnalysisResult(tasks);
    }

    private Result parseTask(JSONObject summary,
                             String currentDateTime) throws JSONException {
        String title = truncateByCodePoint(clean(summary.optString("title")), 20);
        if (title.isEmpty()) throw new JSONException("AI 未返回事项概要");

        String timeType = normalizeTimeType(clean(summary.optString("timeType")));
        String startTime = clean(summary.optString("startTime"));
        String endTime = clean(summary.optString("endTime"));
        String displayTime = clean(summary.optString("displayTime"));
        String timeEvidence = clean(summary.optString("timeEvidence"));

        // Defensive recovery: keep usable timestamps even if a model returns a
        // non-standard timeType such as "Deadline", "截止时间" or extra whitespace.
        if (TaskEntity.TIME_TYPE_UNKNOWN.equals(timeType)
                && (!startTime.isEmpty() || !endTime.isEmpty())) {
            if (containsDeadlineCue(timeEvidence)) {
                timeType = TaskEntity.TIME_TYPE_DEADLINE;
            } else if (!startTime.isEmpty() && !endTime.isEmpty()
                    && !startTime.equals(endTime)) {
                timeType = TaskEntity.TIME_TYPE_RANGE;
            } else {
                timeType = TaskEntity.TIME_TYPE_POINT;
            }
        }

        if (TaskEntity.TIME_TYPE_DEADLINE.equals(timeType)) {
            startTime = fallbackIfBlank(startTime, currentDateTime.substring(0, 16));
            if (endTime.isEmpty()) {
                timeType = TaskEntity.TIME_TYPE_UNKNOWN;
            } else {
                // Deadline display is owned by the client so model wording cannot drift.
                displayTime = "现在 → " + endTime + " 截止";
            }
        } else if (TaskEntity.TIME_TYPE_RANGE.equals(timeType)) {
            if (startTime.isEmpty() || endTime.isEmpty()) timeType = TaskEntity.TIME_TYPE_UNKNOWN;
            displayTime = fallbackIfBlank(displayTime, startTime + " → " + endTime);
        } else if (TaskEntity.TIME_TYPE_POINT.equals(timeType)) {
            String pointTime = fallbackIfBlank(endTime, startTime);
            if (pointTime.isEmpty()) {
                timeType = TaskEntity.TIME_TYPE_UNKNOWN;
            } else {
                startTime = pointTime;
                endTime = pointTime;
                displayTime = fallbackIfBlank(displayTime, pointTime);
            }
        }

        if (TaskEntity.TIME_TYPE_UNKNOWN.equals(timeType)) {
            startTime = "";
            endTime = "";
            displayTime = "未识别到时间";
        }

        String location = fallbackIfBlank(clean(summary.optString("location")), "未识别到地点");
        int estimatedDurationMinutes = Math.max(15,
                Math.min(720, summary.optInt("estimatedDurationMinutes", 60)));
        String difficulty = normalizeEnum(
                clean(summary.optString("difficulty")), "medium", "easy", "medium", "hard");
        String priority = normalizePriority(clean(summary.optString("priority")));
        String recommendedStartTime = clean(summary.optString("recommendedStartTime"));
        String recommendedEndTime = clean(summary.optString("recommendedEndTime"));
        String feasibility = normalizeEnum(
                clean(summary.optString("feasibility")), "unknown",
                "feasible", "at_risk", "impossible", "expired", "unknown");
        String riskReason = clean(summary.optString("riskReason"));
        String submissionEmail = clean(summary.optString("submissionEmail"));
        String emailEvidence = clean(summary.optString("emailEvidence"));
        String eventEvidence = clean(summary.optString("eventEvidence"));
        String locationEvidence = clean(summary.optString("locationEvidence"));
        float eventConfidence = confidence(summary.optDouble("eventConfidence", 0.55d));
        float timeConfidence = confidence(summary.optDouble("timeConfidence", 0.55d));
        float locationConfidence = confidence(summary.optDouble("locationConfidence", 0.55d));

        return new Result(
                title,
                timeType,
                startTime,
                endTime,
                displayTime,
                location,
                estimatedDurationMinutes,
                difficulty,
                priority,
                recommendedStartTime,
                recommendedEndTime,
                feasibility,
                riskReason,
                submissionEmail,
                emailEvidence,
                fallbackIfBlank(eventEvidence, title),
                timeEvidence,
                fallbackIfBlank(locationEvidence, location),
                eventConfidence,
                timeConfidence,
                locationConfidence
        );
    }

    private static float confidence(double value) {
        if (Double.isNaN(value)) return 0.55f;
        return (float) Math.max(0d, Math.min(1d, value));
    }

    private static String normalizePriority(String value) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT);
        if (normalized.contains("high") || normalized.contains("高")) return "High Priority";
        if (normalized.contains("low") || normalized.contains("低")) return "Low Priority";
        return "Medium Priority";
    }

    private static String normalizeEnum(String value, String fallback, String... allowed) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        for (String candidate : allowed) {
            if (candidate.equals(normalized)) return candidate;
        }
        return fallback;
    }

    private static String normalizeTimeType(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("截止") || normalized.contains("截至")) {
            return TaskEntity.TIME_TYPE_DEADLINE;
        }
        if (TaskEntity.TIME_TYPE_RANGE.equals(normalized)
                || TaskEntity.TIME_TYPE_DEADLINE.equals(normalized)
                || TaskEntity.TIME_TYPE_POINT.equals(normalized)) {
            return normalized;
        }
        return TaskEntity.TIME_TYPE_UNKNOWN;
    }

    private static boolean containsDeadlineCue(String value) {
        if (value == null) return false;
        String normalized = value.toLowerCase(Locale.ROOT);
        return normalized.contains("截止")
                || normalized.contains("截至")
                || normalized.contains("最晚")
                || normalized.contains("前提交")
                || normalized.contains("前完成")
                || normalized.contains("deadline")
                || normalized.contains("due");
    }

    private void dispatchFailure(Callback callback, Throwable error) {
        mainHandler.post(() -> callback.onFailure(error));
    }

    private static String readFully(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) output.append(line);
        }
        return output.toString();
    }

    private static String compactError(String error) {
        String cleaned = error == null ? "" : error.replaceAll("\\s+", " ").trim();
        return cleaned.length() > 180 ? cleaned.substring(0, 180) : cleaned;
    }

    private static String clean(String value) {
        if (value == null) return "";
        String cleaned = value.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s{2,}", " ").trim();
        return "null".equalsIgnoreCase(cleaned) ? "" : cleaned;
    }

    private static String fallbackIfBlank(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static String truncateByCodePoint(String value, int maxCodePoints) {
        if (value == null) return "";
        int count = value.codePointCount(0, value.length());
        if (count <= maxCodePoints) return value;
        return value.substring(0, value.offsetByCodePoints(0, maxCodePoints));
    }
}
