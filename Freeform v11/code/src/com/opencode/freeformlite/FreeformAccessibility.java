package com.opencode.freeformlite;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/** Tracks foreground app changes and keeps the converted underlying app alive. */
public class FreeformAccessibility extends AccessibilityService {

    private String lastPackage = null;
    private long lastTime = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable underlyingWatchdog = new Runnable() {
        @Override
        public void run() {
            checkUnderlyingWindow();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        handler.postDelayed(underlyingWatchdog, 1000);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (!FloatingService.serviceRunning) return;

        CharSequence cs = event.getPackageName();
        if (cs == null) return;
        String pkg = cs.toString();
        if (pkg.isEmpty() || pkg.equals(lastPackage)) return;
        if (isNoise(pkg)) return;

        long now = System.currentTimeMillis();
        if (now - lastTime < 150) return;
        lastTime = now;
        lastPackage = pkg;

        Intent i = new Intent(FloatingService.ACTION_FOREGROUND);
        i.setPackage(getPackageName());
        i.putExtra(FloatingService.EXTRA_PACKAGE, pkg);
        try {
            sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    /** Restores the underlying app if the system freeform "−" collapsed its window. */
    private void checkUnderlyingWindow() {
        try {
            if (!FloatingService.serviceRunning) return;
            String target = FloatingService.convertedUnderlyingPackage;
            if (target == null || target.isEmpty()) return;
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows == null) return;
            for (AccessibilityWindowInfo w : windows) {
                AccessibilityNodeInfo root = w.getRoot();
                if (root == null) continue;
                CharSequence p = root.getPackageName();
                if (p != null && target.contentEquals(p)) return;
            }
            Intent i = new Intent(FloatingService.ACTION_RESTORE_UNDERLYING);
            i.setPackage(getPackageName());
            sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    private boolean isNoise(String pkg) {
        if (pkg.equals(getPackageName())) return true;
        String p = pkg.toLowerCase();
        return p.contains("systemui") || p.contains("launcher")
                || p.contains("inputmethod") || p.contains("keyboard")
                || p.startsWith("com.android.server") || p.equals("android");
    }

    @Override
    public void onInterrupt() {
        // nothing to do
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(underlyingWatchdog);
        super.onDestroy();
    }
}
