package com.example.myapplication.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Draws paired card edges: one card's bottom tab fits the next card's top recess. */
public class NotchedCardDrawable extends Drawable {

    public enum EdgeStyle {
        BOTTOM_TAB,
        TOP_RECESS
    }

    private final Paint paint;
    private final Path path;
    private final float cornerRadius;
    private final EdgeStyle edgeStyle;

    public NotchedCardDrawable(int color, float cornerRadius) {
        this(color, cornerRadius, EdgeStyle.BOTTOM_TAB);
    }

    public NotchedCardDrawable(int color, float cornerRadius, EdgeStyle edgeStyle) {
        this.cornerRadius = cornerRadius;
        this.edgeStyle = edgeStyle;
        this.paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.paint.setColor(color);
        this.paint.setStyle(Paint.Style.FILL);
        this.path = new Path();
    }

    public void setColor(int color) {
        paint.setColor(color);
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        updatePath(bounds.width(), bounds.height());
    }

    private void updatePath(float width, float height) {
        path.reset();
        float radius = Math.min(cornerRadius, Math.min(width, height) / 2f);
        float featureHalfWidth = width * 0.11f;
        float featureDepth = Math.min(height * 0.085f, radius * 0.58f);
        float featureCenterX = width * 0.52f;

        if (edgeStyle == EdgeStyle.TOP_RECESS) {
            buildTopRecessPath(width, height, radius, featureCenterX, featureHalfWidth, featureDepth);
        } else {
            buildBottomTabPath(width, height, radius, featureCenterX, featureHalfWidth, featureDepth);
        }
        path.close();
    }

    private void buildBottomTabPath(float width,
                                    float height,
                                    float radius,
                                    float centerX,
                                    float halfWidth,
                                    float depth) {
        float baseBottom = height - depth;
        path.moveTo(radius, 0f);
        path.lineTo(width - radius, 0f);
        path.arcTo(new RectF(width - 2f * radius, 0f, width, 2f * radius), -90f, 90f);
        path.lineTo(width, baseBottom - radius);
        path.arcTo(new RectF(width - 2f * radius, baseBottom - 2f * radius, width, baseBottom), 0f, 90f);
        path.lineTo(centerX + halfWidth, baseBottom);
        path.cubicTo(
                centerX + halfWidth * 0.55f, baseBottom,
                centerX + halfWidth * 0.42f, height,
                centerX, height
        );
        path.cubicTo(
                centerX - halfWidth * 0.42f, height,
                centerX - halfWidth * 0.55f, baseBottom,
                centerX - halfWidth, baseBottom
        );
        path.lineTo(radius, baseBottom);
        path.arcTo(new RectF(0f, baseBottom - 2f * radius, 2f * radius, baseBottom), 90f, 90f);
        path.lineTo(0f, radius);
        path.arcTo(new RectF(0f, 0f, 2f * radius, 2f * radius), 180f, 90f);
    }

    private void buildTopRecessPath(float width,
                                    float height,
                                    float radius,
                                    float centerX,
                                    float halfWidth,
                                    float depth) {
        float baseBottom = height - depth;
        path.moveTo(radius, 0f);
        path.lineTo(centerX - halfWidth, 0f);
        path.cubicTo(
                centerX - halfWidth * 0.55f, 0f,
                centerX - halfWidth * 0.42f, depth,
                centerX, depth
        );
        path.cubicTo(
                centerX + halfWidth * 0.42f, depth,
                centerX + halfWidth * 0.55f, 0f,
                centerX + halfWidth, 0f
        );
        path.lineTo(width - radius, 0f);
        path.arcTo(new RectF(width - 2f * radius, 0f, width, 2f * radius), -90f, 90f);
        path.lineTo(width, baseBottom - radius);
        path.arcTo(new RectF(width - 2f * radius, baseBottom - 2f * radius, width, baseBottom), 0f, 90f);
        path.lineTo(radius, baseBottom);
        path.arcTo(new RectF(0f, baseBottom - 2f * radius, 2f * radius, baseBottom), 90f, 90f);
        path.lineTo(0f, radius);
        path.arcTo(new RectF(0f, 0f, 2f * radius, 2f * radius), 180f, 90f);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
