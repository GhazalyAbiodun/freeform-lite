package com.opencode.freeformlite;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.DisplayMetrics;

/** Shared helper for freeform launches using public ActivityOptions bundle keys. */
public final class Freeform {
    public static final int WINDOWING_MODE_FULLSCREEN = 1;
    public static final int WINDOWING_MODE_FREEFORM = 5;

    private static final String KEY_MODE = "android.activity.windowingMode";
    private static final String KEY_BOUNDS = "android:activity.launchBounds";
    private static final String KEY_AVOID_MOVE_TO_FRONT = "android.activity.avoidMoveToFront";

    private Freeform() {
    }

    /** Builds freeform options. "behind" avoids stealing focus when moving/resizing. */
    public static Bundle options(Rect bounds, boolean behind) {
        ActivityOptions opts = ActivityOptions.makeBasic();
        opts.setLaunchBounds(bounds);
        Bundle b = opts.toBundle();
        if (b == null) b = new Bundle();
        if (behind) {
            Bundle bb = ActivityOptions.makeTaskLaunchBehind().toBundle();
            if (bb != null) b.putAll(bb);
            b.putBoolean(KEY_AVOID_MOVE_TO_FRONT, true);
        }
        b.putInt(KEY_MODE, WINDOWING_MODE_FREEFORM);
        b.putParcelable(KEY_BOUNDS, new Rect(bounds));
        return b;
    }

    public static Bundle options(Rect bounds) {
        return options(bounds, false);
    }

    /** Computes bounds from the live screen so rotation / resolution never pushes a window off-screen. */
    public static Rect boundsForSlot(Context c, int slot) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int sw = dm.widthPixels;
        int sh = dm.heightPixels;
        int w = Math.max(260, Math.min(400, sw * 45 / 100));
        int h = Math.max(360, Math.min(620, sh * 40 / 100));
        int margin = Math.max(6, sw / 72);
        int topBase = Math.max(70, sh / 20);

        int col = slot % 2;
        int row = (slot / 2) % 2;
        int left = (col == 0) ? margin : sw - w - margin;
        int top = topBase + row * Math.max(60, (sh - topBase - h) / 2);

        left = Math.max(0, Math.min(left, sw - w));
        top = Math.max(topBase, Math.min(top, Math.max(topBase, sh - h - 24)));
        return new Rect(left, top, left + w, top + h);
    }

    /** Bounds for the "underlying" app: almost the whole screen, below the status bar. */
    public static Rect boundsForBase(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int sw = dm.widthPixels;
        int sh = dm.heightPixels;
        int top = Math.max(70, sh / 20);
        return new Rect(0, top, sw, sh);
    }

    public static Bundle optionsForSlot(Context c, int slot) {
        return options(boundsForSlot(c, slot));
    }

    public static void launch(Context c, String pkg, String activity, int slot) {
        launchAt(c, pkg, activity, boundsForSlot(c, slot), false);
    }

    /** Re-launches an existing freeform task at explicit bounds (moves / resizes it). */
    public static void launchAt(Context c, String pkg, String activity, Rect bounds, boolean behind) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setClassName(pkg, activity);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i, options(bounds, behind));
    }

    public static void launchAt(Context c, String pkg, String activity, Rect bounds) {
        launchAt(c, pkg, activity, bounds, false);
    }

    /** Used when restoring a converted underlying app to fullscreen. */
    public static void launchFullscreen(Context c, String pkg, String activity) {
        ActivityOptions opts = ActivityOptions.makeBasic();
        Bundle b = opts.toBundle();
        if (b == null) b = new Bundle();
        b.putInt(KEY_MODE, WINDOWING_MODE_FULLSCREEN);
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setClassName(pkg, activity);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i, b);
    }
}
