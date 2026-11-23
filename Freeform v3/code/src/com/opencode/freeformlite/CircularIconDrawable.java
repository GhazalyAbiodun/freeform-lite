package com.opencode.freeformlite;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/** Draws an app icon as a circle with a white ring, used for each bubble. */
public class CircularIconDrawable extends Drawable {

    private final Bitmap bitmap;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CircularIconDrawable(Drawable icon, int size) {
        if (icon instanceof BitmapDrawable
                && ((BitmapDrawable) icon).getBitmap() != null) {
            bitmap = ((BitmapDrawable) icon).getBitmap();
        } else {
            bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bitmap);
            icon.setBounds(0, 0, size, size);
            icon.draw(c);
        }
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Color.WHITE);
        ring.setStrokeWidth(3f);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int cx = b.centerX();
        int cy = b.centerY();
        int r = Math.min(b.width(), b.height()) / 2 - 3;
        if (r <= 0) return;

        Path clip = new Path();
        clip.addCircle(cx, cy, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        Rect src = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
        Rect dst = new Rect(cx - r, cy - r, cx + r, cy + r);
        canvas.drawBitmap(bitmap, src, dst, paint);
        canvas.restore();
        canvas.drawCircle(cx, cy, r, ring);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        ring.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        paint.setColorFilter(cf);
        ring.setColorFilter(cf);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
