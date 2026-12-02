package com.example.myapplication.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.LinearInterpolator;

import com.example.myapplication.R;
import com.example.myapplication.data.entity.TaskEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Interactive completion map. Every finished task becomes a floating dog companion.
 * The network supports drag, pinch zoom, mouse hover and Ctrl + mouse-wheel zoom.
 */
public final class TaskConstellationView extends View {

    private static final String[] ENCOURAGEMENTS = {
            "又点亮了一颗小星星！",
            "今天的你也在稳稳向前。",
            "完成比完美更闪亮。",
            "每一步都算数，继续保持！",
            "小狗伙伴为你鼓掌啦！",
            "积少成多，你正在变得更强。"
    };
    private static final int[] DOG_DRAWABLES = {
            R.drawable.dog_star_cream,
            R.drawable.dog_star_glasses,
            R.drawable.dog_star_corgi,
            R.drawable.dog_star_border_collie,
            R.drawable.dog_star_bandana
    };
    private static final int[] NODE_COLORS = {
            0xFFCBE076, 0xFFA9A3D3, 0xFF839B82, 0xFF708A9E,
            0xFFD9A5A5, 0xFFE4C89A, 0xFF9BBCC5, 0xFFC7A8C8
    };

    private final Paint lineGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particleGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint planetShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectedGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dogImagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    // Retained by the unused legacy vector helpers; star nodes now use dog bitmaps.
    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featureHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shapeDescriptionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint encouragementPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tempRect = new RectF();
    private final Rect dogSourceRect = new Rect();
    private final Path tempPath = new Path();
    private final Bitmap[] dogBitmaps = new Bitmap[DOG_DRAWABLES.length];

    private final List<TaskEntity> tasks = new ArrayList<>();
    private final List<PointF> nodes = new ArrayList<>();
    private final List<int[]> connectionEdges = new ArrayList<>();
    private int selectedIndex = -1;
    private String encouragement = "";
    private String shapeName = "等待点亮";
    private String shapeDescription = "完成任务后将出现星座";

    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;
    private final int touchSlop;
    private ValueAnimator driftAnimator;
    private float driftPhase;
    private float viewportScale = 1f;
    private float panX;
    private float panY;
    private float lastTouchX;
    private float lastTouchY;
    private float downTouchX;
    private float downTouchY;
    private boolean dragging;

    public TaskConstellationView(Context context) {
        this(context, null);
    }

    public TaskConstellationView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TaskConstellationView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClickable(true);
        setFocusable(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        configurePaints();
        loadDogBitmaps();

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                zoomAt(detector.getFocusX(), detector.getFocusY(), detector.getScaleFactor());
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent event) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent event) {
                int hit = findNode(event.getX(), event.getY());
                if (hit >= 0) selectNode(hit, true);
                performClick();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent event) {
                resetViewport();
                return true;
            }
        });
    }

    public void setCompletedTasks(List<TaskEntity> completedTasks) {
        tasks.clear();
        if (completedTasks != null) tasks.addAll(completedTasks);
        selectedIndex = -1;
        encouragement = "";
        resetViewport();
        rebuildNodes(getWidth(), getHeight());
        updateContentDescription();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startDriftAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (driftAnimator != null) driftAnimator.cancel();
        driftAnimator = null;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        rebuildNodes(width, height);
        updateContentDescription();
    }

    private void updateContentDescription() {
        setContentDescription(tasks.isEmpty()
                ? "完成星图，暂时没有已完成任务"
                : "完成星图，已点亮 " + tasks.size() + " 个小狗伙伴，当前形状为"
                + shapeName + "，" + shapeDescription);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawAmbientStars(canvas);
        drawHeader(canvas);
        if (nodes.isEmpty()) {
            drawEmptyState(canvas);
            return;
        }

        canvas.save();
        applyViewport(canvas);
        drawConnections(canvas);
        drawNodes(canvas);
        canvas.restore();

        if (selectedIndex >= 0 && selectedIndex < tasks.size()) {
            drawTaskDetail(canvas, tasks.get(selectedIndex));
        } else {
            hintPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("拖动探索 · 双指缩放 · 点击小狗查看详情", getWidth() / 2f, getHeight() - dp(17), hintPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downTouchX = lastTouchX = event.getX();
                downTouchY = lastTouchY = event.getY();
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!scaleDetector.isInProgress() && event.getPointerCount() == 1) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    if (!dragging) {
                        float totalX = event.getX() - downTouchX;
                        float totalY = event.getY() - downTouchY;
                        dragging = totalX * totalX + totalY * totalY > touchSlop * touchSlop;
                    }
                    if (dragging) {
                        panX = clamp(panX + dx, -getWidth() * 0.72f, getWidth() * 0.72f);
                        panY = clamp(panY + dy, -getHeight() * 0.55f, getHeight() * 0.55f);
                        invalidate();
                    }
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL
                && (event.getMetaState() & KeyEvent.META_CTRL_ON) != 0
                && (event.getSource() & InputDevice.SOURCE_CLASS_POINTER) != 0) {
            float wheel = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            zoomAt(event.getX(), event.getY(), wheel > 0f ? 1.12f : 0.89f);
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER
                || event.getActionMasked() == MotionEvent.ACTION_HOVER_MOVE) {
            int hit = findNode(event.getX(), event.getY());
            if (hit >= 0) {
                selectNode(hit, false);
            } else if (selectedIndex >= 0) {
                selectedIndex = -1;
                invalidate();
            }
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) {
            selectedIndex = -1;
            invalidate();
            return true;
        }
        return super.onHoverEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void loadDogBitmaps() {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 4;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        for (int index = 0; index < DOG_DRAWABLES.length; index++) {
            dogBitmaps[index] = BitmapFactory.decodeResource(
                    getResources(), DOG_DRAWABLES[index], options);
        }
    }

    private void configurePaints() {
        lineGlowPaint.setColor(0x4AD4F859);
        lineGlowPaint.setStrokeWidth(dp(7));
        lineGlowPaint.setStyle(Paint.Style.STROKE);
        lineGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        lineGlowPaint.setMaskFilter(new BlurMaskFilter(dp(5), BlurMaskFilter.Blur.NORMAL));

        linePaint.setStrokeWidth(dp(1.4f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        particleGlowPaint.setColor(0xBFD4F859);
        particleGlowPaint.setMaskFilter(new BlurMaskFilter(dp(5), BlurMaskFilter.Blur.NORMAL));
        particlePaint.setColor(0xFFFFFFFF);

        planetShadowPaint.setColor(0x66000000);
        planetShadowPaint.setMaskFilter(new BlurMaskFilter(dp(7), BlurMaskFilter.Blur.NORMAL));

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(2.2f));
        selectedGlowPaint.setStyle(Paint.Style.STROKE);
        selectedGlowPaint.setStrokeWidth(dp(7));
        selectedGlowPaint.setColor(0xA6D4F859);
        selectedGlowPaint.setMaskFilter(new BlurMaskFilter(dp(6), BlurMaskFilter.Blur.NORMAL));
        dogImagePaint.setDither(true);

        headingPaint.setColor(Color.WHITE);
        headingPaint.setTextSize(sp(13));
        headingPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        shapeDescriptionPaint.setColor(0xA8FFFFFF);
        shapeDescriptionPaint.setTextSize(sp(9.5f));

        countPaint.setColor(0xBFD4F859);
        countPaint.setTextSize(sp(11));
        countPaint.setTextAlign(Paint.Align.RIGHT);
        countPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        detailBackgroundPaint.setColor(0xF2F8F8F5);
        detailBackgroundPaint.setShadowLayer(dp(12), 0f, dp(4), 0x66000000);
        detailTitlePaint.setColor(0xFF1A1A1A);
        detailTitlePaint.setTextSize(sp(13));
        detailTitlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        detailTextPaint.setColor(0xFF66686A);
        detailTextPaint.setTextSize(sp(10.5f));
        encouragementPaint.setColor(0xFF65772B);
        encouragementPaint.setTextSize(sp(10.5f));
        encouragementPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        hintPaint.setColor(0xA8FFFFFF);
        hintPaint.setTextSize(sp(10.5f));
        starPaint.setColor(0x66FFFFFF);
    }

    private void startDriftAnimation() {
        if (driftAnimator != null) driftAnimator.cancel();
        driftAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        driftAnimator.setDuration(7_600L);
        driftAnimator.setRepeatCount(ValueAnimator.INFINITE);
        driftAnimator.setInterpolator(new LinearInterpolator());
        driftAnimator.addUpdateListener(animation -> {
            driftPhase = (float) animation.getAnimatedValue();
            invalidate();
        });
        driftAnimator.start();
    }

    private void rebuildNodes(int width, int height) {
        nodes.clear();
        connectionEdges.clear();
        int count = tasks.size();
        if (count == 0 || width <= 0 || height <= 0) return;

        ConstellationPattern pattern = constellationFor(count);
        List<PointF> normalized;
        if (pattern != null) {
            shapeName = pattern.name;
            shapeDescription = pattern.description;
            normalized = new ArrayList<>();
            for (float[] anchor : pattern.anchors) {
                normalized.add(new PointF(anchor[0], anchor[1]));
            }
            for (int[] edge : pattern.edges) connectionEdges.add(edge);
        } else if (count <= 2) {
            shapeName = count == 1 ? "初星" : "双星航线";
            shapeDescription = count == 1 ? "第一位伙伴已经苏醒" : "两颗星正彼此照亮";
            float[][] anchors = {{0.28f, 0.60f}, {0.72f, 0.40f}};
            normalized = samplePath(anchors, count, false);
            if (count == 2) connectionEdges.add(new int[]{0, 1});
        } else {
            shapeName = "成长星河";
            shapeDescription = "继续完成任务，解锁特定主星数量的星座";
            normalized = buildStarRiver(count);
            for (int index = 0; index < count - 1; index++) {
                connectionEdges.add(new int[]{index, index + 1});
            }
            for (int index = 0; index + 3 < count; index += 4) {
                connectionEdges.add(new int[]{index, index + 3});
            }
        }

        float left = dp(32);
        float right = width - dp(32);
        float top = dp(70);
        float bottom = height - dp(108);
        for (PointF point : normalized) {
            nodes.add(new PointF(
                    left + point.x * (right - left),
                    top + point.y * (bottom - top)
            ));
        }
    }

    private List<PointF> buildStarRiver(int count) {
        List<PointF> result = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            float progress = count == 1 ? 0.5f : index / (float) (count - 1);
            float x = 0.08f + progress * 0.84f;
            float y = 0.50f + 0.32f * (float) Math.sin(progress * Math.PI * 2.6f);
            y += ((index % 3) - 1) * 0.035f;
            result.add(new PointF(x, clamp(y, 0.08f, 0.92f)));
        }
        return result;
    }

    private ConstellationPattern constellationFor(int count) {
        switch (count) {
            case 3:
                return new ConstellationPattern("三角座", "3 颗主星 · 坚定而清晰的三角",
                        new float[][]{{0.50f, 0.08f}, {0.12f, 0.88f}, {0.88f, 0.88f}},
                        new int[][]{{0, 1}, {1, 2}, {2, 0}});
            case 4:
                return new ConstellationPattern("南十字座", "4 颗主星 · 指向前路的十字",
                        new float[][]{{0.50f, 0.05f}, {0.50f, 0.94f}, {0.10f, 0.48f}, {0.90f, 0.48f}},
                        new int[][]{{0, 1}, {2, 3}});
            case 5:
                return new ConstellationPattern("仙后座", "5 颗主星 · 夜空中的 W 王冠",
                        new float[][]{{0.06f, 0.26f}, {0.27f, 0.76f}, {0.50f, 0.25f},
                                {0.73f, 0.76f}, {0.94f, 0.26f}},
                        chainEdges(5));
            case 6:
                return new ConstellationPattern("天鹅座", "6 颗主星 · 展翼飞翔的北十字",
                        new float[][]{{0.50f, 0.04f}, {0.50f, 0.37f}, {0.50f, 0.92f},
                                {0.08f, 0.37f}, {0.92f, 0.37f}, {0.76f, 0.75f}},
                        new int[][]{{0, 1}, {1, 2}, {3, 1}, {1, 4}, {2, 5}});
            case 7:
                return new ConstellationPattern("北斗七星", "7 颗主星 · 辨认方向的斗柄",
                        new float[][]{{0.05f, 0.22f}, {0.25f, 0.35f}, {0.43f, 0.31f},
                                {0.61f, 0.49f}, {0.70f, 0.70f}, {0.88f, 0.68f}, {0.95f, 0.47f}},
                        chainEdges(7));
            case 8:
                return new ConstellationPattern("天蝎座", "8 颗主星 · 昂首卷尾的守护者",
                        new float[][]{{0.08f, 0.12f}, {0.23f, 0.30f}, {0.39f, 0.42f},
                                {0.51f, 0.60f}, {0.56f, 0.80f}, {0.71f, 0.93f},
                                {0.89f, 0.80f}, {0.83f, 0.61f}},
                        chainEdges(8));
            case 9:
                return new ConstellationPattern("狮子座", "9 颗主星 · 镰刀鬃毛与强健身躯",
                        new float[][]{{0.08f, 0.78f}, {0.15f, 0.51f}, {0.27f, 0.27f},
                                {0.42f, 0.43f}, {0.34f, 0.66f}, {0.57f, 0.65f},
                                {0.75f, 0.34f}, {0.94f, 0.48f}, {0.79f, 0.84f}},
                        new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 0},
                                {4, 5}, {5, 6}, {6, 7}, {7, 8}, {8, 5}});
            case 10:
                return new ConstellationPattern("摩羯座", "10 颗主星 · 山海之间的跃迁",
                        new float[][]{{0.06f, 0.33f}, {0.19f, 0.17f}, {0.39f, 0.26f},
                                {0.58f, 0.12f}, {0.82f, 0.28f}, {0.94f, 0.50f},
                                {0.78f, 0.78f}, {0.53f, 0.91f}, {0.28f, 0.78f}, {0.12f, 0.60f}},
                        closeChainEdges(10));
            case 12:
                return new ConstellationPattern("双鱼座", "12 颗主星 · 两片星海由羁绊相连",
                        new float[][]{{0.07f, 0.25f}, {0.17f, 0.10f}, {0.31f, 0.19f},
                                {0.28f, 0.38f}, {0.14f, 0.43f}, {0.40f, 0.50f},
                                {0.60f, 0.50f}, {0.86f, 0.43f}, {0.72f, 0.38f},
                                {0.69f, 0.19f}, {0.83f, 0.10f}, {0.93f, 0.25f}},
                        new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 0}, {4, 5},
                                {5, 6}, {6, 7}, {7, 8}, {8, 9}, {9, 10}, {10, 11}, {11, 7}});
            default:
                return null;
        }
    }

    private static int[][] chainEdges(int count) {
        int[][] edges = new int[Math.max(0, count - 1)][2];
        for (int index = 0; index < count - 1; index++) {
            edges[index][0] = index;
            edges[index][1] = index + 1;
        }
        return edges;
    }

    private static int[][] closeChainEdges(int count) {
        int[][] edges = new int[count][2];
        for (int index = 0; index < count; index++) {
            edges[index][0] = index;
            edges[index][1] = (index + 1) % count;
        }
        return edges;
    }

    private static final class ConstellationPattern {
        final String name;
        final String description;
        final float[][] anchors;
        final int[][] edges;

        ConstellationPattern(String name, String description, float[][] anchors, int[][] edges) {
            this.name = name;
            this.description = description;
            this.anchors = anchors;
            this.edges = edges;
        }
    }

    private List<PointF> samplePath(float[][] anchors, int count, boolean closePath) {
        if (count <= 0) return Collections.emptyList();
        if (count == 1) return Collections.singletonList(new PointF(0.5f, 0.5f));
        int segmentCount = closePath ? anchors.length : anchors.length - 1;
        float[] lengths = new float[segmentCount];
        float totalLength = 0f;
        for (int index = 0; index < segmentCount; index++) {
            float[] start = anchors[index];
            float[] end = anchors[(index + 1) % anchors.length];
            float dx = end[0] - start[0];
            float dy = end[1] - start[1];
            lengths[index] = (float) Math.sqrt(dx * dx + dy * dy);
            totalLength += lengths[index];
        }

        List<PointF> result = new ArrayList<>();
        for (int pointIndex = 0; pointIndex < count; pointIndex++) {
            float progress = closePath ? pointIndex / (float) count : pointIndex / (float) (count - 1);
            float target = progress * totalLength;
            float consumed = 0f;
            for (int segment = 0; segment < segmentCount; segment++) {
                float next = consumed + lengths[segment];
                if (target <= next || segment == segmentCount - 1) {
                    float local = lengths[segment] == 0f ? 0f : (target - consumed) / lengths[segment];
                    float[] start = anchors[segment];
                    float[] end = anchors[(segment + 1) % anchors.length];
                    result.add(new PointF(
                            start[0] + (end[0] - start[0]) * local,
                            start[1] + (end[1] - start[1]) * local
                    ));
                    break;
                }
                consumed = next;
            }
        }
        return result;
    }

    private void drawHeader(Canvas canvas) {
        canvas.drawText(shapeName, dp(18), dp(26), headingPaint);
        canvas.drawText("已点亮 " + tasks.size(), getWidth() - dp(18), dp(26), countPaint);
        canvas.drawText(ellipsize(shapeDescription, shapeDescriptionPaint, getWidth() - dp(36)),
                dp(18), dp(44), shapeDescriptionPaint);
    }

    private void drawAmbientStars(Canvas canvas) {
        float[][] stars = {
                {0.10f, 0.22f, 1.2f}, {0.88f, 0.18f, 1.7f}, {0.79f, 0.49f, 1.1f},
                {0.36f, 0.17f, 0.9f}, {0.20f, 0.54f, 1.4f}, {0.92f, 0.72f, 0.8f}
        };
        for (int index = 0; index < stars.length; index++) {
            float shimmer = 0.55f + 0.45f * (float) Math.sin(driftPhase * 1.4f + index);
            starPaint.setAlpha((int) (45 + shimmer * 90));
            canvas.drawCircle(
                    getWidth() * stars[index][0] + panX * 0.04f,
                    getHeight() * stars[index][1] + panY * 0.04f,
                    dp(stars[index][2]),
                    starPaint
            );
        }
    }

    private void drawEmptyState(Canvas canvas) {
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f - dp(8);
        drawDogCompanion(canvas, 0, centerX, centerY, dp(31), false);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("完成第一个任务，唤醒你的小狗伙伴", centerX, centerY + dp(62), hintPaint);
    }

    private void applyViewport(Canvas canvas) {
        canvas.translate(panX, panY);
        canvas.scale(viewportScale, viewportScale, getWidth() / 2f, getHeight() / 2f);
    }

    private void drawConnections(Canvas canvas) {
        if (nodes.size() < 2 || connectionEdges.isEmpty()) return;
        for (int index = 0; index < connectionEdges.size(); index++) {
            int[] edge = connectionEdges.get(index);
            if (edge.length < 2 || edge[0] < 0 || edge[1] < 0
                    || edge[0] >= nodes.size() || edge[1] >= nodes.size()) continue;
            float startX = floatingX(edge[0]);
            float startY = floatingY(edge[0]);
            float endX = floatingX(edge[1]);
            float endY = floatingY(edge[1]);

            canvas.drawLine(startX, startY, endX, endY, lineGlowPaint);
            linePaint.setShader(new LinearGradient(
                    startX,
                    startY,
                    endX,
                    endY,
                    new int[]{0x55FFFFFF, 0xFFD4F859, 0x66A9A3D3},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawLine(startX, startY, endX, endY, linePaint);
            linePaint.setShader(null);

            float progress = (driftPhase / ((float) Math.PI * 2f) + index * 0.19f) % 1f;
            float particleX = startX + (endX - startX) * progress;
            float particleY = startY + (endY - startY) * progress;
            canvas.drawCircle(particleX, particleY, dp(3.5f), particleGlowPaint);
            canvas.drawCircle(particleX, particleY, dp(1.35f), particlePaint);
        }
    }

    private void drawNodes(Canvas canvas) {
        float radius = nodeRadius();
        for (int index = 0; index < nodes.size(); index++) {
            boolean selected = index == selectedIndex;
            float selectedPulse = selected
                    ? 1.12f + 0.03f * (float) Math.sin(driftPhase * 2.2f)
                    : 1f;
            drawDogCompanion(
                    canvas,
                    index,
                    floatingX(index),
                    floatingY(index),
                    radius * selectedPulse,
                    selected
            );
        }
    }

    private void drawDogCompanion(Canvas canvas,
                                  int index,
                                  float centerX,
                                  float centerY,
                                  float radius,
                                  boolean selected) {
        TaskAchievementClassifier.Achievement achievement = index >= 0 && index < tasks.size()
                ? TaskAchievementClassifier.classify(tasks.get(index))
                : TaskAchievementClassifier.classify(null);
        float tierScale = achievement.tier == TaskAchievementClassifier.TIER_HARD ? 1.12f
                : (achievement.tier == TaskAchievementClassifier.TIER_EASY ? 0.92f : 1f);
        radius *= tierScale;
        int categoryColor = categoryColor(achievement.category, index);

        planetShadowPaint.setAlpha(selected ? 190 : 125);
        tempRect.set(
                centerX - radius * 0.82f,
                centerY + radius * 0.66f,
                centerX + radius * 0.82f,
                centerY + radius * 1.08f
        );
        canvas.drawOval(tempRect, planetShadowPaint);

        if (selected) canvas.drawCircle(centerX, centerY, radius * 1.22f, selectedGlowPaint);

        int variant = Math.floorMod(achievement.dogVariant, dogBitmaps.length);
        Bitmap dog = dogBitmaps[variant];
        if (dog != null && !dog.isRecycled()) {
            int size = Math.min(dog.getWidth(), dog.getHeight());
            int left = (dog.getWidth() - size) / 2;
            int top = (dog.getHeight() - size) / 2;
            dogSourceRect.set(left, top, left + size, top + size);
            tempRect.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);
            tempPath.reset();
            tempPath.addCircle(centerX, centerY, radius, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(tempPath);
            canvas.drawBitmap(dog, dogSourceRect, tempRect, dogImagePaint);
            canvas.restore();
        } else {
            dogImagePaint.setColor(categoryColor);
            canvas.drawCircle(centerX, centerY, radius, dogImagePaint);
        }

        ringPaint.setShader(null);
        ringPaint.setColor(categoryColor);
        ringPaint.setStrokeWidth(selected ? dp(3.3f) : dp(2.2f));
        canvas.drawCircle(centerX, centerY, radius * 1.02f, ringPaint);

        int tierColor = achievement.tier == TaskAchievementClassifier.TIER_HARD
                ? 0xFFFFD45C
                : (achievement.tier == TaskAchievementClassifier.TIER_MEDIUM
                ? 0xFFE8D7FF : 0xE6FFFFFF);
        ringPaint.setColor(tierColor);
        ringPaint.setStrokeWidth(achievement.tier == TaskAchievementClassifier.TIER_HARD
                ? dp(2.8f) : dp(1.4f));
        canvas.drawCircle(centerX, centerY, radius * 0.91f, ringPaint);
        ringPaint.setShader(null);
    }

    private void drawAnimalEars(Canvas canvas,
                                int visualKind,
                                int tier,
                                float x,
                                float y,
                                float radius,
                                int base,
                                int dark,
                                int light) {
        facePaint.setColor(dark);
        facePaint.setShadowLayer(dp(4), 0f, dp(2), 0x66000000);
        if (visualKind == TaskAchievementClassifier.VISUAL_SMALL_EARS) {
            float earHeight = tier == TaskAchievementClassifier.TIER_EASY ? 0.60f : 0.43f;
            drawRotatedOval(canvas, x - radius * 0.42f, y - radius * 0.82f,
                    radius * 0.23f, radius * earHeight, -12f, facePaint);
            drawRotatedOval(canvas, x + radius * 0.42f, y - radius * 0.82f,
                    radius * 0.23f, radius * earHeight, 12f, facePaint);
            facePaint.setColor(adjustColor(light, 1.08f));
            drawRotatedOval(canvas, x - radius * 0.42f, y - radius * 0.82f,
                    radius * 0.09f, radius * earHeight * 0.68f, -12f, facePaint);
            drawRotatedOval(canvas, x + radius * 0.42f, y - radius * 0.82f,
                    radius * 0.09f, radius * earHeight * 0.68f, 12f, facePaint);
        } else if (visualKind == TaskAchievementClassifier.VISUAL_POINTED_EARS) {
            float size = tier == TaskAchievementClassifier.TIER_HARD ? 0.62f : 0.50f;
            drawTriangleEar(canvas, x - radius * 0.62f, y - radius * 0.66f,
                    radius * size, dark, false);
            drawTriangleEar(canvas, x + radius * 0.62f, y - radius * 0.66f,
                    radius * size, dark, true);
        } else if (visualKind == TaskAchievementClassifier.VISUAL_ELEPHANT) {
            facePaint.setColor(dark);
            tempRect.set(x - radius * 1.05f, y - radius * 0.72f, x - radius * 0.48f, y + radius * 0.28f);
            canvas.drawOval(tempRect, facePaint);
            tempRect.set(x + radius * 0.48f, y - radius * 0.72f, x + radius * 1.05f, y + radius * 0.28f);
            canvas.drawOval(tempRect, facePaint);
        } else if (visualKind == TaskAchievementClassifier.VISUAL_BIRD) {
            drawTriangleEar(canvas, x - radius * 0.32f, y - radius * 0.72f,
                    radius * 0.30f, dark, false);
            drawTriangleEar(canvas, x + radius * 0.32f, y - radius * 0.72f,
                    radius * 0.30f, dark, true);
        } else if (visualKind == TaskAchievementClassifier.VISUAL_SEA) {
            facePaint.setColor(dark);
            tempPath.reset();
            tempPath.moveTo(x - radius * 0.72f, y + radius * 0.08f);
            tempPath.lineTo(x - radius * 1.15f, y - radius * 0.30f);
            tempPath.lineTo(x - radius * 1.02f, y + radius * 0.38f);
            tempPath.close();
            canvas.drawPath(tempPath, facePaint);
            canvas.save();
            canvas.scale(-1f, 1f, x, y);
            canvas.drawPath(tempPath, facePaint);
            canvas.restore();
        } else {
            canvas.drawCircle(x - radius * 0.58f, y - radius * 0.58f, radius * 0.34f, facePaint);
            canvas.drawCircle(x + radius * 0.58f, y - radius * 0.58f, radius * 0.34f, facePaint);
            if (tier == TaskAchievementClassifier.TIER_HARD) {
                ringPaint.setColor(0x99E5B85C);
                ringPaint.setStrokeWidth(radius * 0.28f);
                canvas.drawCircle(x, y, radius * 1.02f, ringPaint);
            }
        }
        facePaint.clearShadowLayer();
    }

    private void drawAnimalFace(Canvas canvas,
                                int visualKind,
                                int tier,
                                float x,
                                float y,
                                float radius) {
        float eyeY = y - radius * 0.10f;
        float eyeOffset = radius * 0.34f;
        float eyeRadius = Math.max(dp(1.7f), radius * 0.095f);

        if (visualKind == TaskAchievementClassifier.VISUAL_POINTED_EARS) {
            facePaint.setColor(0xD9FFF7E7);
            tempPath.reset();
            tempPath.moveTo(x, y + radius * 0.52f);
            tempPath.lineTo(x - radius * 0.55f, y - radius * 0.10f);
            tempPath.quadTo(x, y + radius * 0.10f, x + radius * 0.55f, y - radius * 0.10f);
            tempPath.close();
            canvas.drawPath(tempPath, facePaint);
        }

        featurePaint.setColor(0xFF202226);
        canvas.drawCircle(x - eyeOffset, eyeY, eyeRadius, featurePaint);
        canvas.drawCircle(x + eyeOffset, eyeY, eyeRadius, featurePaint);
        featureHighlightPaint.setColor(0xE6FFFFFF);
        canvas.drawCircle(x - eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.30f, eyeRadius * 0.30f, featureHighlightPaint);
        canvas.drawCircle(x + eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.30f, eyeRadius * 0.30f, featureHighlightPaint);

        facePaint.setColor(0xCFFFFFFF);
        tempRect.set(
                x - radius * 0.35f,
                y + radius * 0.08f,
                x + radius * 0.35f,
                y + radius * 0.55f
        );
        canvas.drawOval(tempRect, facePaint);

        if (visualKind == TaskAchievementClassifier.VISUAL_BIRD) {
            featurePaint.setColor(tier == TaskAchievementClassifier.TIER_HARD
                    ? 0xFFE2A733 : 0xFFF0BE56);
            tempPath.reset();
            tempPath.moveTo(x, y + radius * 0.12f);
            tempPath.lineTo(x - radius * 0.18f, y + radius * 0.32f);
            tempPath.lineTo(x + radius * 0.18f, y + radius * 0.32f);
            tempPath.close();
            canvas.drawPath(tempPath, featurePaint);
        } else if (visualKind == TaskAchievementClassifier.VISUAL_ELEPHANT) {
            featurePaint.setColor(0xFF454A4E);
            featurePaint.setStyle(Paint.Style.STROKE);
            featurePaint.setStrokeWidth(Math.max(dp(2f), radius * 0.12f));
            tempPath.reset();
            tempPath.moveTo(x, y + radius * 0.16f);
            tempPath.cubicTo(x - radius * 0.05f, y + radius * 0.48f,
                    x + radius * 0.18f, y + radius * 0.72f,
                    x + radius * 0.31f, y + radius * 0.50f);
            canvas.drawPath(tempPath, featurePaint);
            featurePaint.setStyle(Paint.Style.FILL);
        } else {
            featurePaint.setColor(visualKind == TaskAchievementClassifier.VISUAL_SMALL_EARS
                    ? 0xFFB96D7C : 0xFF27292D);
            canvas.drawCircle(x, y + radius * 0.20f,
                    Math.max(dp(1.5f), radius * 0.09f), featurePaint);
        }
        featurePaint.setStyle(Paint.Style.STROKE);
        featurePaint.setStrokeWidth(Math.max(dp(1f), radius * 0.045f));
        featurePaint.setStrokeCap(Paint.Cap.ROUND);
        tempRect.set(x - radius * 0.18f, y + radius * 0.19f, x, y + radius * 0.43f);
        canvas.drawArc(tempRect, 275f, 90f, false, featurePaint);
        tempRect.set(x, y + radius * 0.19f, x + radius * 0.18f, y + radius * 0.43f);
        canvas.drawArc(tempRect, 175f, 90f, false, featurePaint);
        featurePaint.setStyle(Paint.Style.FILL);

        if (tier == TaskAchievementClassifier.TIER_HARD) {
            featurePaint.setColor(0xCC2A2520);
            featurePaint.setStrokeWidth(Math.max(dp(1f), radius * 0.055f));
            for (int stripe = -1; stripe <= 1; stripe++) {
                canvas.drawLine(x + stripe * radius * 0.18f, y - radius * 0.68f,
                        x + stripe * radius * 0.13f, y - radius * 0.43f, featurePaint);
            }
        }
    }

    private int categoryColor(String category, int index) {
        int base;
        switch (category) {
            case "学习": base = 0xFF8C9FE8; break;
            case "工作": base = 0xFF7EAA88; break;
            case "运动": base = 0xFFE1A061; break;
            case "创作": base = 0xFFD891B7; break;
            case "社交": base = 0xFF69B8B8; break;
            default: base = NODE_COLORS[Math.floorMod(index, NODE_COLORS.length)]; break;
        }
        return base;
    }

    private void drawRotatedOval(Canvas canvas,
                                 float centerX,
                                 float centerY,
                                 float halfWidth,
                                 float halfHeight,
                                 float degrees,
                                 Paint paint) {
        canvas.save();
        canvas.rotate(degrees, centerX, centerY);
        tempRect.set(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight);
        canvas.drawOval(tempRect, paint);
        canvas.restore();
    }

    private void drawTriangleEar(Canvas canvas,
                                 float centerX,
                                 float centerY,
                                 float size,
                                 int color,
                                 boolean mirror) {
        facePaint.setColor(color);
        tempPath.reset();
        tempPath.moveTo(centerX, centerY - size * 0.75f);
        tempPath.lineTo(centerX + (mirror ? size * 0.58f : -size * 0.58f), centerY + size * 0.55f);
        tempPath.lineTo(centerX + (mirror ? -size * 0.35f : size * 0.35f), centerY + size * 0.38f);
        tempPath.close();
        canvas.drawPath(tempPath, facePaint);
        facePaint.setColor(0x88FFE8EC);
        canvas.save();
        canvas.scale(0.55f, 0.55f, centerX, centerY);
        canvas.drawPath(tempPath, facePaint);
        canvas.restore();
    }

    private void drawTaskDetail(Canvas canvas, TaskEntity task) {
        RectF bubble = new RectF(dp(12), getHeight() - dp(78), getWidth() - dp(12), getHeight() - dp(10));
        canvas.drawRoundRect(bubble, dp(19), dp(19), detailBackgroundPaint);
        float textLeft = bubble.left + dp(14);
        float maxWidth = bubble.width() - dp(28);
        String title = safe(task.getTitle(), "未命名任务");
        TaskAchievementClassifier.Achievement achievement = TaskAchievementClassifier.classify(task);
        String details = achievement.category + " · " + achievement.difficulty
                + " · " + achievement.companion;
        canvas.drawText(ellipsize(title, detailTitlePaint, maxWidth), textLeft, bubble.top + dp(21), detailTitlePaint);
        canvas.drawText(ellipsize(details, detailTextPaint, maxWidth), textLeft, bubble.top + dp(40), detailTextPaint);
        canvas.drawText(ellipsize(encouragement, encouragementPaint, maxWidth), textLeft, bubble.top + dp(59), encouragementPaint);
    }

    private void selectNode(int index, boolean announce) {
        if (index < 0 || index >= tasks.size()) return;
        if (selectedIndex != index) {
            selectedIndex = index;
            long seed = tasks.get(index).getId() + System.nanoTime();
            TaskAchievementClassifier.Achievement achievement =
                    TaskAchievementClassifier.classify(tasks.get(index));
            encouragement = achievement.reward + " · "
                    + ENCOURAGEMENTS[(int) Math.floorMod(seed, ENCOURAGEMENTS.length)];
            invalidate();
        }
        if (announce) {
            TaskEntity task = tasks.get(index);
            TaskAchievementClassifier.Achievement achievement =
                    TaskAchievementClassifier.classify(task);
            setContentDescription(safe(task.getTitle(), "未命名任务") + "，"
                    + achievement.category + "，" + achievement.difficulty + "，"
                    + achievement.companion + "，" + encouragement);
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
        }
    }

    private int findNode(float screenX, float screenY) {
        float worldX = (screenX - panX - getWidth() / 2f) / viewportScale + getWidth() / 2f;
        float worldY = (screenY - panY - getHeight() / 2f) / viewportScale + getHeight() / 2f;
        float hitRadius = nodeRadius() * 1.72f;
        for (int index = nodes.size() - 1; index >= 0; index--) {
            float dx = worldX - floatingX(index);
            float dy = worldY - floatingY(index);
            if (dx * dx + dy * dy <= hitRadius * hitRadius) return index;
        }
        return -1;
    }

    private void zoomAt(float focusX, float focusY, float factor) {
        float oldScale = viewportScale;
        float newScale = clamp(oldScale * factor, 0.72f, 2.35f);
        if (Math.abs(newScale - oldScale) < 0.001f) return;

        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        float worldFocusX = (focusX - panX - centerX) / oldScale + centerX;
        float worldFocusY = (focusY - panY - centerY) / oldScale + centerY;
        viewportScale = newScale;
        panX = focusX - centerX - (worldFocusX - centerX) * newScale;
        panY = focusY - centerY - (worldFocusY - centerY) * newScale;
        panX = clamp(panX, -getWidth() * 0.72f, getWidth() * 0.72f);
        panY = clamp(panY, -getHeight() * 0.55f, getHeight() * 0.55f);
        invalidate();
    }

    private void resetViewport() {
        viewportScale = 1f;
        panX = 0f;
        panY = 0f;
        invalidate();
    }

    private float floatingX(int index) {
        return nodes.get(index).x + (float) Math.sin(driftPhase + index * 0.91f) * dp(3.1f);
    }

    private float floatingY(int index) {
        return nodes.get(index).y + (float) Math.cos(driftPhase * 0.78f + index * 1.27f) * dp(4.4f);
    }

    private float nodeRadius() {
        int count = tasks.size();
        if (count <= 8) return dp(25);
        if (count <= 14) return dp(21);
        if (count <= 22) return dp(17);
        return dp(14);
    }

    private int adjustColor(int color, float factor) {
        int red = Math.min(255, Math.max(0, Math.round(Color.red(color) * factor)));
        int green = Math.min(255, Math.max(0, Math.round(Color.green(color) * factor)));
        int blue = Math.min(255, Math.max(0, Math.round(Color.blue(color) * factor)));
        return Color.rgb(red, green, blue);
    }

    private String ellipsize(String text, Paint paint, float maxWidth) {
        if (paint.measureText(text) <= maxWidth) return text;
        String suffix = "…";
        int end = text.length();
        while (end > 0 && paint.measureText(text.substring(0, end) + suffix) > maxWidth) end--;
        return text.substring(0, end) + suffix;
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                value,
                getResources().getDisplayMetrics()
        );
    }
}
