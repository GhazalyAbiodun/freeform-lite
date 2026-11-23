package com.opencode.freeformlite;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/** Watches foreground app changes only while bubbles exist, to dim the active one. */
public class FreeformAccessibility extends AccessibilityService {

    private String lastPackage = null;
    private long lastTime = 0;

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
