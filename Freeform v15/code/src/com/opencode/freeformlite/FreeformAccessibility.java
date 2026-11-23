package com.opencode.freeformlite;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

/** Watches foreground app changes only while bubbles exist, to dim the active one. */
public class FreeformAccessibility extends AccessibilityService {

    public static FreeformAccessibility instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastPackage = null;
    private long lastTime = 0;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    /** Hides freeform windows the same way the system HOME action does. */
    public void minimizeAll() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    performGlobalAction(GLOBAL_ACTION_HOME);
                } catch (Throwable ignored) {
                }
            }
        });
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
}
