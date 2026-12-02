package com.example.myapplication.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays the source image, reveals OCR line boxes, then keeps key information
 * visible while the redundant content fades into the background.
 */
public class OcrHighlightView extends View {

    public static final int TYPE_NORMAL = 0;
    public static final int TYPE_EVENT = 1;
    public static final int TYPE_TIME = 2;
    public static final int TYPE_LOCATION = 3;

    public static final class Region {
        public final Rect bounds;
        public final int type;

        public Region(Rect bounds, int type) {
            this.bounds = new Rect(bounds);
            this.type = type;
        }

        public boolean isKey() {
            return type != TYPE_NORMAL;
        }
    }

    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path glassClipPath = new Path();
    private final List<Region> regions = new ArrayList<>();
    private final RectF imageRect = new RectF();

    private Bitmap bitmap;
    private float progress;
    private float evidenceProgress = 1f;
    private float consolidationProgress;
    private boolean evidenceSequenceActive;
    private ValueAnimator animator;
    private ValueAnimator evidenceAnimator;
    private ValueAnimator consolidationAnimator;

    public OcrHighlightView(Context context) {
        super(context);
        init();
    }

    public OcrHighlightView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public OcrHighlightView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        boxPaint.setStrokeWidth(dp(2));
        boxPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setResult(Bitmap source, List<Region> detectedRegions) {
        bitmap = source;
        regions.clear();
        if (detectedRegions != null) regions.addAll(detectedRegions);
        sortRegionsTopToBottom();
        progress = 0f;
        evidenceProgress = 1f;
        evidenceSequenceActive = false;
        consolidationProgress = 0f;
        requestLayout();
        invalidate();
    }

    /** Replaces heuristic OCR regions with the evidence selected by the AI. */
    public void updateRegions(List<Region> analyzedRegions) {
        regions.clear();
        if (analyzedRegions != null) regions.addAll(analyzedRegions);
        sortRegionsTopToBottom();
        evidenceProgress = 0f;
        evidenceSequenceActive = true;
        invalidate();
    }

    /** Reveals AI-selected evidence one fragment at a time from top to bottom. */
    public void startEvidenceRevealAnimation(Runnable onFinished) {
        if (evidenceAnimator != null) evidenceAnimator.cancel();
        int keyCount = getKeyRegionCount();
        if (keyCount == 0) {
            evidenceProgress = 1f;
            invalidate();
            if (onFinished != null) onFinished.run();
            return;
        }
        evidenceAnimator = ValueAnimator.ofFloat(0f, 1f);
        evidenceAnimator.setDuration(Math.min(1800L, 650L + keyCount * 230L));
        evidenceAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        evidenceAnimator.addUpdateListener(valueAnimator -> {
            evidenceProgress = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        evidenceAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!cancelled && onFinished != null) onFinished.run();
            }
        });
        evidenceAnimator.start();
    }

    public void startRevealAnimation(Runnable onFinished) {
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(3200L);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addUpdateListener(valueAnimator -> {
            progress = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (onFinished != null) postDelayed(onFinished, 500L);
            }
        });
        animator.start();
    }

    /** Enlarges the retained source fragments before they merge into the result card. */
    public void startConsolidationAnimation(Runnable onFinished) {
        if (consolidationAnimator != null) consolidationAnimator.cancel();
        consolidationAnimator = ValueAnimator.ofFloat(0f, 1f);
        consolidationAnimator.setDuration(680L);
        consolidationAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        consolidationAnimator.addUpdateListener(valueAnimator -> {
            consolidationProgress = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        consolidationAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (onFinished != null) onFinished.run();
            }
        });
        consolidationAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        if (evidenceAnimator != null) evidenceAnimator.cancel();
        if (consolidationAnimator != null) consolidationAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null || bitmap.isRecycled()) return;

        calculateImageRect();

        float focus = clamp((progress - 0.28f) / 0.34f);
        float fade = clamp((progress - 0.55f) / 0.45f);

        // Fade the source as a whole, then redraw only key source fragments below.
        fadePaint.setColor(Color.argb(Math.round(248f * fade), 244, 247, 250));
        canvas.drawRoundRect(imageRect, dp(16), dp(16), fadePaint);

        int totalRegions = regions.size();
        int keyCount = getKeyRegionCount();
        int keyIndex = 0;
        for (int regionIndex = 0; regionIndex < totalRegions; regionIndex++) {
            Region region = regions.get(regionIndex);
            RectF mapped = mapRegion(region.bounds);
            float verticalPosition = clamp((mapped.centerY() - imageRect.top) / imageRect.height());
            float lineReveal = staggeredReveal(progress, regionIndex, totalRegions, 0.72f, 0.20f);
            float lineFocus = clamp(focus * 1.12f - verticalPosition * 0.12f);
            float sweep = clamp(progress * 1.18f - verticalPosition * 0.18f);
            if (region.isKey()) {
                if (evidenceSequenceActive) {
                    lineReveal = staggeredReveal(evidenceProgress, keyIndex, keyCount, 0.68f, 0.28f);
                    lineFocus = lineReveal;
                    sweep = lineReveal;
                }
                keyIndex++;
                if (consolidationProgress > 0f) {
                    float growX = mapped.width() * 0.07f * consolidationProgress;
                    float growY = mapped.height() * 0.14f * consolidationProgress;
                    mapped.inset(-growX, -growY);
                }
                drawRefractedFragment(canvas, mapped, lineReveal, lineFocus);
                drawLiquidGlassBox(canvas, mapped, region.type, lineReveal, lineFocus, sweep);
            } else {
                drawNormalBox(canvas, mapped, lineReveal, lineFocus);
            }
        }
    }

    private float staggeredReveal(float phase,
                                  int index,
                                  int count,
                                  float lastStart,
                                  float revealWindow) {
        if (count <= 1) return clamp(phase / revealWindow);
        float start = lastStart * index / (float) (count - 1);
        return clamp((phase - start) / revealWindow);
    }

    private int getKeyRegionCount() {
        int count = 0;
        for (Region region : regions) if (region.isKey()) count++;
        return count;
    }

    private void sortRegionsTopToBottom() {
        regions.sort((left, right) -> {
            int top = Integer.compare(left.bounds.top, right.bounds.top);
            return top != 0 ? top : Integer.compare(left.bounds.left, right.bounds.left);
        });
    }

    private void calculateImageRect() {
        float availableWidth = getWidth() - getPaddingLeft() - getPaddingRight();
        float availableHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        float scale = Math.min(availableWidth / bitmap.getWidth(), availableHeight / bitmap.getHeight());
        float width = bitmap.getWidth() * scale;
        float height = bitmap.getHeight() * scale;
        float left = getPaddingLeft() + (availableWidth - width) / 2f;
        float top = getPaddingTop() + (availableHeight - height) / 2f;
        imageRect.set(left, top, left + width, top + height);
    }

    private RectF mapRegion(Rect source) {
        float scaleX = imageRect.width() / bitmap.getWidth();
        float scaleY = imageRect.height() / bitmap.getHeight();
        float padding = dp(3);
        return new RectF(
                imageRect.left + source.left * scaleX - padding,
                imageRect.top + source.top * scaleY - padding,
                imageRect.left + source.right * scaleX + padding,
                imageRect.top + source.bottom * scaleY + padding
        );
    }

    private void drawNormalBox(Canvas canvas, RectF box, float reveal, float focus) {
        int alpha = Math.round(150f * reveal * (1f - focus));
        if (alpha <= 0) return;
        boxPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        boxPaint.setColor(Color.argb(alpha / 2, 255, 255, 255));
        boxPaint.setStrokeWidth(dp(1));
        canvas.drawRoundRect(box, dp(4), dp(4), boxPaint);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setColor(Color.argb(alpha, 255, 255, 255));
        canvas.drawRoundRect(box, dp(4), dp(4), boxPaint);
    }

    private void drawRefractedFragment(Canvas canvas, RectF box, float reveal, float focus) {
        if (reveal <= 0f) return;
        float radius = Math.min(box.height() / 2f, dp(12));
        int saveCount = canvas.save();
        clipToRoundRect(canvas, box, radius);
        float lensScale = 1.012f + 0.024f * focus + 0.018f * consolidationProgress;
        canvas.scale(lensScale, lensScale, box.centerX(), box.centerY());
        imagePaint.setAlpha(Math.round(255f * reveal));
        canvas.drawBitmap(bitmap, null, imageRect, imagePaint);
        imagePaint.setAlpha(255);
        canvas.restoreToCount(saveCount);
    }

    /**
     * Android Canvas approximation of Liquid Glass: magnified content, translucent
     * tint, a dynamic specular rim and a light sweep that follows the OCR scan.
     */
    private void drawLiquidGlassBox(Canvas canvas,
                                    RectF box,
                                    int type,
                                    float reveal,
                                    float focus,
                                    float sweep) {
        if (reveal <= 0f) return;
        int color;
        if (type == TYPE_TIME) {
            color = Color.rgb(203, 224, 118);
        } else if (type == TYPE_LOCATION) {
            color = Color.rgb(183, 181, 214);
        } else {
            color = Color.rgb(33, 33, 33);
        }

        float radius = Math.min(box.height() / 2f, dp(13 + 3 * focus));
        float materialStrength = clamp(0.55f * focus + 0.45f * consolidationProgress);

        // Soft floating depth under the material.
        boxPaint.setStyle(Paint.Style.FILL);
        boxPaint.setColor(Color.argb(Math.round(72f * reveal), 10, 14, 20));
        boxPaint.setShadowLayer(
                dp(9 + 3 * materialStrength),
                0f,
                dp(3),
                Color.argb(Math.round(105f * reveal), 13, 18, 28)
        );
        canvas.drawRoundRect(box, radius, radius, boxPaint);
        boxPaint.clearShadowLayer();

        // Translucent tinted body: bright upper-left, denser lower-right.
        glassPaint.setStyle(Paint.Style.FILL);
        glassPaint.setShader(new LinearGradient(
                box.left,
                box.top,
                box.right,
                box.bottom,
                new int[]{
                        Color.argb(Math.round((82f + 38f * focus) * reveal), 255, 255, 255),
                        withAlpha(color, Math.round((34f + 42f * focus) * reveal)),
                        Color.argb(Math.round((30f + 32f * materialStrength) * reveal), 255, 255, 255)
                },
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(box, radius, radius, glassPaint);
        glassPaint.setShader(null);

        // A concentrated glow near the upper-left edge behaves like a small lens.
        sheenPaint.setStyle(Paint.Style.FILL);
        sheenPaint.setShader(new RadialGradient(
                box.left + box.width() * 0.22f,
                box.top + box.height() * 0.18f,
                Math.max(box.width(), box.height()) * 0.72f,
                new int[]{
                        Color.argb(Math.round(115f * reveal), 255, 255, 255),
                        Color.argb(Math.round(28f * reveal), 255, 255, 255),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(box, radius, radius, sheenPaint);
        sheenPaint.setShader(null);

        // Moving specular band, staggered by line position in onDraw().
        int sweepSave = canvas.save();
        clipToRoundRect(canvas, box, radius);
        float sweepCenter = box.left - box.width() * 0.7f + box.width() * 2.4f * sweep;
        float sweepHalfWidth = Math.max(dp(10), box.width() * 0.16f);
        sheenPaint.setShader(new LinearGradient(
                sweepCenter - sweepHalfWidth,
                box.top,
                sweepCenter + sweepHalfWidth,
                box.bottom,
                new int[]{Color.TRANSPARENT, Color.argb(Math.round(150f * reveal), 255, 255, 255), Color.TRANSPARENT},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRect(box, sheenPaint);
        sheenPaint.setShader(null);
        canvas.restoreToCount(sweepSave);

        // Bright-to-dark rim creates the characteristic optical edge separation.
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(dp(1.35f + 0.45f * focus));
        rimPaint.setShader(new LinearGradient(
                box.left,
                box.top,
                box.right,
                box.bottom,
                new int[]{
                        Color.argb(Math.round(235f * reveal), 255, 255, 255),
                        Color.argb(Math.round(70f * reveal), 255, 255, 255),
                        withAlpha(color, Math.round(165f * reveal)),
                        Color.argb(Math.round(190f * reveal), 255, 255, 255)
                },
                new float[]{0f, 0.34f, 0.72f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(box, radius, radius, rimPaint);
        rimPaint.setShader(null);

        RectF innerRim = new RectF(box);
        innerRim.inset(dp(2), dp(2));
        rimPaint.setStrokeWidth(dp(0.7f));
        rimPaint.setColor(Color.argb(Math.round((70f + 65f * focus) * reveal), 255, 255, 255));
        canvas.drawRoundRect(innerRim, Math.max(0f, radius - dp(2)), Math.max(0f, radius - dp(2)), rimPaint);
    }

    private void clipToRoundRect(Canvas canvas, RectF box, float radius) {
        glassClipPath.reset();
        glassClipPath.addRoundRect(box, radius, radius, Path.Direction.CW);
        canvas.clipPath(glassClipPath);
    }

    private int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
