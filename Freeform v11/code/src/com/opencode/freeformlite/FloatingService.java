package com.opencode.freeformlite;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Foreground service: persistent icon bubbles, global "+" picker, and freeform launches. */
public class FloatingService extends Service {

    public static final String ACTION_FOREGROUND = "com.opencode.freeformlite.FOREGROUND";
    public static final String ACTION_LAUNCH_PKG = "com.opencode.freeformlite.LAUNCH_PKG";
    public static final String ACTION_UNDO_CLOSE = "com.opencode.freeformlite.UNDO_CLOSE";
    public static final String ACTION_SHOW_ADD = "com.opencode.freeformlite.SHOW_ADD";
    public static final String ACTION_REPOSITION = "com.opencode.freeformlite.REPOSITION";
    public static final String ACTION_RESTORE_UNDERLYING =
            "com.opencode.freeformlite.RESTORE_UNDERLYING";
    public static final String EXTRA_PACKAGE = "pkg";

    public static volatile boolean serviceRunning = false;
    public static volatile int activeSessionCount = 0;
    public static volatile String convertedUnderlyingPackage = null;

    private static final String CHANNEL_ID = "freeform_pro_channel";
    private static final String PREF = "freeform_prefs";
    private static final String PREF_SESSIONS = "sessions";
    private static final String PREF_SHOW_ADD = "show_add";
    private static final String PREF_AUTOSTART = "autostart";
    private static final String PREF_UNDERLYING_PKG = "underlying_pkg";
    private static final String PREF_UNDERLYING_ACT = "underlying_act";
    private static final int CLOSE_SIZE = 76;
    private static final int UNDO_NOTIFICATION_ID = 2;

    private WindowManager wm;
    private SharedPreferences prefs;
    private final List<Session> sessions = new ArrayList<>();
    private final IBinder binder = new LocalBinder();

    private View addBubble;
    private WindowManager.LayoutParams addLp;

    private View picker;
    private WindowManager.LayoutParams pickerLp;
    private boolean pickerShown = false;
    private List<AppItem> allApps = null;

    private View closeZone;
    private WindowManager.LayoutParams closeLp;
    private int closeX, closeY;

    private String lastForegroundPkg;
    private String convertedPkg;
    private String convertedActivity;
    private long lastUnderlyingRestore;

    private final BroadcastReceiver fgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent == null ? null : intent.getAction();
            if (action == null) return;
            if (ACTION_FOREGROUND.equals(action)) {
                lastForegroundPkg = intent.getStringExtra(EXTRA_PACKAGE);
                updateBubbles(lastForegroundPkg);
            } else if (ACTION_LAUNCH_PKG.equals(action)) {
                String pkg = intent.getStringExtra(EXTRA_PACKAGE);
                if (pkg != null) launchByPackage(pkg);
            } else if (ACTION_UNDO_CLOSE.equals(action)) {
                String pkg = intent.getStringExtra(EXTRA_PACKAGE);
                if (pkg != null) launchByPackage(pkg);
            } else if (ACTION_RESTORE_UNDERLYING.equals(action)) {
                restoreUnderlyingIfMinimized();
            } else if (ACTION_REPOSITION.equals(action)) {
                String pkg = intent.getStringExtra(EXTRA_PACKAGE);
                int slot = intent.getIntExtra("slot", 0);
                if (pkg != null) {
                    Session s = find(pkg);
                    if (s != null) {
                        s.index = slot;
                        s.bounds = Freeform.boundsForSlot(FloatingService.this, slot);
                        Freeform.launchAt(FloatingService.this, s.pkg, s.activity, s.bounds, true);
                    }
                }
            }
        }
    };

    public class LocalBinder extends Binder {
        public FloatingService getService() {
            return FloatingService.this;
        }
    }

    private static class Session {
        final String pkg;
        final String activity;
        final String label;
        int index;
        final Drawable icon;
        View bubble;
        WindowManager.LayoutParams lp;
        Rect bounds;
        long lastTap;

        Session(String pkg, String activity, String label, int index, Drawable icon) {
            this.pkg = pkg;
            this.activity = activity;
            this.label = label;
            this.index = index;
            this.icon = icon;
        }
    }

    private static class AppItem {
        final String label;
        final String pkg;
        final String activity;
        final Drawable icon;

        AppItem(String label, String pkg, String activity, Drawable icon) {
            this.label = label;
            this.pkg = pkg;
            this.activity = activity;
            this.icon = icon;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        serviceRunning = true;
        prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        convertedPkg = prefs.getString(PREF_UNDERLYING_PKG, null);
        convertedActivity = prefs.getString(PREF_UNDERLYING_ACT, null);
        convertedUnderlyingPackage = convertedPkg;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();
        startForeground(1, buildMainNotification());

        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_FOREGROUND);
        filter.addAction(ACTION_LAUNCH_PKG);
        filter.addAction(ACTION_RESTORE_UNDERLYING);
        filter.addAction(ACTION_REPOSITION);
        try {
            registerReceiver(fgReceiver, filter);
        } catch (Throwable ignored) {
        }

        createCloseZone();
        if (prefs.getBoolean(PREF_SHOW_ADD, true)) showAddBubble();
        restoreSessions();
        updateCount();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_SHOW_ADD.equals(intent.getAction())) {
            showAddBubble();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.channel_name),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription(getString(R.string.notif_text));
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private PendingIntent serviceIntent(String action, String pkg, int requestCode) {
        Intent i = new Intent(this, FloatingService.class);
        i.setAction(action);
        if (pkg != null) i.putExtra(EXTRA_PACKAGE, pkg);
        return PendingIntent.getService(this, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildMainNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent addPi = serviceIntent(ACTION_SHOW_ADD, null, 4);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(openPi)
                .setOngoing(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            b.addAction(new Notification.Action.Builder(
                    android.R.drawable.ic_input_add, "Show + bubble", addPi).build());
        }
        return b.build();
    }

    private void postUndo(String pkg, String label) {
        try {
            PendingIntent undoPi = serviceIntent(ACTION_UNDO_CLOSE, pkg, 5);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                b = new Notification.Builder(this, CHANNEL_ID);
            } else {
                b = new Notification.Builder(this);
            }
            b.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Closed " + label)
                    .setContentText("Tap to reopen in freeform")
                    .setContentIntent(undoPi)
                    .setAutoCancel(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                b.addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_revert, "Undo", undoPi).build());
            }
            NotificationManager nm =
                    (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(UNDO_NOTIFICATION_ID, b.build());
        } catch (Throwable ignored) {
        }
    }

    /* -------------------------- persistence --------------------------- */

    private void updateCount() {
        activeSessionCount = sessions.size();
    }

    private void saveSessions() {
        try {
            StringBuilder sb = new StringBuilder();
            for (Session s : sessions) {
                int x = s.lp == null ? 20 : s.lp.x;
                int y = s.lp == null ? 400 : s.lp.y;
                Rect b = s.bounds == null ? Freeform.boundsForSlot(this, s.index) : s.bounds;
                sb.append(s.pkg).append('|').append(s.activity).append('|')
                        .append(s.label).append('|').append(x).append('|')
                        .append(y).append('|').append(b.left).append('|')
                        .append(b.top).append('|').append(b.right).append('|')
                        .append(b.bottom).append('\n');
            }
            prefs.edit().putString(PREF_SESSIONS, sb.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    private void restoreSessions() {
        try {
            String raw = prefs.getString(PREF_SESSIONS, "");
            String[] lines = raw.split("\n");
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) continue;
                String[] p = line.split("\\|", -1);
                if (p.length < 5) continue;
                Session s = new Session(p[0], p[1], p[2], sessions.size(), iconFor(p[0], p[1]));
                s.bounds = Freeform.boundsForSlot(this, s.index);
                if (p.length >= 9) {
                    try {
                        s.bounds = new Rect(Integer.parseInt(p[5]), Integer.parseInt(p[6]),
                                Integer.parseInt(p[7]), Integer.parseInt(p[8]));
                    } catch (Throwable ignored) {
                    }
                }
                sessions.add(s);
                createBubbleFor(s);
                try {
                    s.lp.x = Integer.parseInt(p[3]);
                    s.lp.y = Integer.parseInt(p[4]);
                } catch (Throwable ignored) {
                    s.lp.x = 20 + (s.index % 3) * 72;
                    s.lp.y = 400 + (s.index / 3) * 72;
                }
                wm.addView(s.bubble, s.lp);
            }
        } catch (Throwable ignored) {
        }
    }

    /* ---------------------------- icons -------------------------------- */

    private Drawable iconFor(String pkg, String activity) {
        try {
            PackageManager pm = getPackageManager();
            try {
                return pm.getActivityIcon(new ComponentName(pkg, activity));
            } catch (Throwable ignored) {
                return pm.getApplicationIcon(pkg);
            }
        } catch (Throwable ignored) {
            return new ColorDrawable(Color.parseColor("#607D8B"));
        }
    }

    /* --------------------------- "+" bubble ---------------------------- */

    public void showAddBubble() {
        try {
            if (addBubble != null) return;
            TextView b = new TextView(this);
            b.setText("+");
            b.setTextColor(Color.WHITE);
            b.setTextSize(22f);
            b.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable gd =
                    new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            gd.setColor(Color.parseColor("#FFE65100"));
            gd.setStroke(3, Color.WHITE);
            b.setBackground(gd);

            if (sessions.isEmpty()) convertUnderlyingToFreeform();
            int screenW = getResources().getDisplayMetrics().widthPixels;
            addLp = new WindowManager.LayoutParams(
                    62, 62,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            addLp.gravity = Gravity.TOP | Gravity.START;
            addLp.x = Math.max(4, screenW - 74);
            addLp.y = 260;

            b.setOnTouchListener(dragTouch(addLp, new Runnable() {
                @Override
                public void run() {
                    togglePicker();
                }
            }, null, true));

            wm.addView(b, addLp);
            addBubble = b;
            prefs.edit().putBoolean(PREF_SHOW_ADD, true).apply();
        } catch (Throwable t) {
            Toast.makeText(this, "Bubble failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void hideAddBubble() {
        try {
            if (addBubble != null) {
                wm.removeView(addBubble);
                addBubble = null;
            }
        } catch (Throwable ignored) {
        }
        prefs.edit().putBoolean(PREF_SHOW_ADD, false).apply();
    }

    public boolean isAddBubbleShown() {
        return addBubble != null;
    }

    /* ------------------------ generic drag ----------------------------- */

    /**
     * Touch handler used by bubbles and the picker header.
     * @param onTap  called on a tap with no movement (may be null)
     * @param onDrop called after a drag ends (may be null)
     */
    private View.OnTouchListener dragTouch(final WindowManager.LayoutParams lp,
                                           final Runnable onTap,
                                           final Runnable onDrop,
                                           final boolean allowClose) {
        return new View.OnTouchListener() {
            int startX, startY, initX, initY;
            boolean moved;
            boolean overClose;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = (int) event.getRawX();
                        startY = (int) event.getRawY();
                        initX = lp.x;
                        initY = lp.y;
                        moved = false;
                        overClose = false;
                        if (allowClose) setCloseZoneVisible(true);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) event.getRawX() - startX;
                        int dy = (int) event.getRawY() - startY;
                        if (Math.abs(dx) > 6 || Math.abs(dy) > 6) moved = true;
                        lp.x = initX + dx;
                        lp.y = initY + dy;
                        try {
                            wm.updateViewLayout(v, lp);
                        } catch (Throwable ignored) {
                        }
                        if (allowClose) {
                            boolean over = isOverCloseZone(lp) || isOffScreen(lp);
                            if (over != overClose) {
                                overClose = over;
                                highlightCloseZone(over);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (allowClose) setCloseZoneVisible(false);
                        if (moved) {
                            if (onDrop != null) onDrop.run();
                        } else if (onTap != null) {
                            onTap.run();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (allowClose) setCloseZoneVisible(false);
                        return true;
                    default:
                        return false;
                }
            }
        };
    }

    /* --------------------------- app picker ---------------------------- */

    private void ensureApps() {
        if (allApps != null) return;
        List<AppItem> out = new ArrayList<>();
        try {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
            for (ResolveInfo ri : resolved) {
                out.add(new AppItem(ri.loadLabel(pm).toString(),
                        ri.activityInfo.packageName, ri.activityInfo.name,
                        ri.loadIcon(pm)));
            }
            Collections.sort(out, new Comparator<AppItem>() {
                @Override
                public int compare(AppItem a, AppItem b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
        } catch (Throwable ignored) {
        }
        allApps = out;
    }

    private void togglePicker() {
        if (pickerShown) hidePicker();
        else showPicker();
    }

    private ArrayAdapter<AppItem> adapterFor(final List<AppItem> data) {
        return new ArrayAdapter<AppItem>(this, android.R.layout.simple_list_item_1, data) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                AppItem item = getItem(position);
                LinearLayout row = new LinearLayout(FloatingService.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(10, 8, 10, 8);
                ImageView iv = new ImageView(FloatingService.this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(44, 44));
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if (item != null && item.icon != null) iv.setImageDrawable(item.icon);
                TextView tv = new TextView(FloatingService.this);
                tv.setText(item == null ? "" : item.label);
                tv.setTextColor(Color.BLACK);
                tv.setTextSize(15f);
                tv.setPadding(14, 0, 0, 0);
                row.addView(iv, new LinearLayout.LayoutParams(44, 44));
                row.addView(tv, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                return row;
            }
        };
    }

    private void showPicker() {
        if (pickerShown) return;
        try {
            ensureApps();
            final List<AppItem> filtered = new ArrayList<>(allApps);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Color.WHITE);
            card.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_OUTSIDE) {
                        hidePicker();
                        return true;
                    }
                    return false;
                }
            });
            card.setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                    if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                        hidePicker();
                        return true;
                    }
                    return false;
                }
            });

            TextView header = new TextView(this);
            header.setText("Open in freeform  (drag to move)");
            header.setTextColor(Color.WHITE);
            header.setTextSize(15f);
            header.setBackgroundColor(Color.parseColor("#424242"));
            header.setPadding(16, 12, 16, 12);
            card.addView(header, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            final EditText search = new EditText(this);
            search.setHint("Search apps");
            search.setSingleLine(true);
            search.setTextColor(Color.BLACK);
            search.setBackgroundColor(Color.parseColor("#F5F5F5"));
            search.setPadding(14, 12, 14, 12);
            card.addView(search, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            final ListView lv = new ListView(this);
            final ArrayAdapter<AppItem>[] adapterRef = new ArrayAdapter[1];
            adapterRef[0] = adapterFor(filtered);
            lv.setAdapter(adapterRef[0]);
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    AppItem app = (AppItem) parent.getItemAtPosition(position);
                    hidePicker();
                    if (app != null) launchApp(app.pkg, app.activity, app.label);
                }
            });
            card.addView(lv, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

            search.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    String q = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                    filtered.clear();
                    for (AppItem item : allApps) {
                        if (q.isEmpty() || item.label.toLowerCase(Locale.getDefault()).contains(q)) {
                            filtered.add(item);
                        }
                    }
                    ArrayAdapter<AppItem> next = adapterFor(filtered);
                    adapterRef[0] = next;
                    lv.setAdapter(next);
                }
            });

            TextView close = new TextView(this);
            close.setText("Close");
            close.setTextColor(Color.parseColor("#B71C1C"));
            close.setGravity(Gravity.CENTER);
            close.setPadding(8, 14, 8, 14);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hidePicker();
                }
            });
            card.addView(close, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            int screenW = getResources().getDisplayMetrics().widthPixels;
            int screenH = getResources().getDisplayMetrics().heightPixels;
            int w = Math.min(380, screenW - 30);
            int h = Math.min(600, screenH - 160);

            pickerLp = new WindowManager.LayoutParams(
                    w, h,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            pickerLp.gravity = Gravity.TOP | Gravity.START;
            pickerLp.x = Math.max(8, (screenW - w) / 2);
            pickerLp.y = 100;

            header.setOnTouchListener(dragTouch(pickerLp, null, null, false));
            card.setFocusable(true);

            wm.addView(card, pickerLp);
            picker = card;
            pickerShown = true;
        } catch (Throwable t) {
            Toast.makeText(this, "Picker failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void hidePicker() {
        if (pickerShown && picker != null) {
            try {
                wm.removeView(picker);
            } catch (Throwable ignored) {
            }
        }
        picker = null;
        pickerShown = false;
    }

    /* ------------------------- close "X" target ------------------------ */

    private void createCloseZone() {
        try {
            TextView x = new TextView(this);
            x.setText("X");
            x.setTextColor(Color.WHITE);
            x.setTextSize(28f);
            x.setGravity(Gravity.CENTER);
            x.setBackground(closeDrawable(false));
            x.setVisibility(View.GONE);

            int screenW = getResources().getDisplayMetrics().widthPixels;
            int screenH = getResources().getDisplayMetrics().heightPixels;
            closeX = Math.max(8, (screenW - CLOSE_SIZE) / 2);
            closeY = Math.max(8, screenH - CLOSE_SIZE - 30);

            closeLp = new WindowManager.LayoutParams(
                    CLOSE_SIZE, CLOSE_SIZE,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            closeLp.gravity = Gravity.TOP | Gravity.START;
            closeLp.x = closeX;
            closeLp.y = closeY;
            wm.addView(x, closeLp);
            closeZone = x;
        } catch (Throwable ignored) {
        }
    }

    private android.graphics.drawable.GradientDrawable closeDrawable(boolean hot) {
        android.graphics.drawable.GradientDrawable gd =
                new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(hot ? "#FF1744" : "#D32F2F"));
        gd.setStroke(3, Color.WHITE);
        return gd;
    }

    private void setCloseZoneVisible(boolean visible) {
        if (closeZone == null) return;
        try {
            closeZone.setVisibility(visible ? View.VISIBLE : View.GONE);
            if (!visible) ((TextView) closeZone).setBackground(closeDrawable(false));
        } catch (Throwable ignored) {
        }
    }

    private void highlightCloseZone(boolean hot) {
        if (closeZone == null) return;
        try {
            ((TextView) closeZone).setBackground(closeDrawable(hot));
            ((TextView) closeZone).setTextSize(hot ? 34f : 28f);
        } catch (Throwable ignored) {
        }
    }

    private boolean isOverCloseZone(WindowManager.LayoutParams lp) {
        if (closeZone == null) return false;
        int cx = lp.x + 29;
        int cy = lp.y + 29;
        int pad = 28;
        return cx >= closeX - pad && cx <= closeX + CLOSE_SIZE + pad
                && cy >= closeY - pad && cy <= closeY + CLOSE_SIZE + pad;
    }

    private boolean isOffScreen(WindowManager.LayoutParams lp) {
        try {
            int w = getResources().getDisplayMetrics().widthPixels;
            int h = getResources().getDisplayMetrics().heightPixels;
            int cx = lp.x + 29;
            int cy = lp.y + 29;
            return cx < -60 || cx > w + 60 || cy < -60 || cy > h + 60;
        } catch (Throwable t) {
            return false;
        }
    }

    /* --------------------- underlying app handling -------------------- */

    /** Resolves the launcher activity for a package so it can be re-launched in a different mode. */
    private String launcherActivityFor(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            main.setPackage(pkg);
            List<ResolveInfo> infos = pm.queryIntentActivities(main, 0);
            if (!infos.isEmpty()) return infos.get(0).activityInfo.name;
            main = new Intent(Intent.ACTION_MAIN);
            main.setPackage(pkg);
            infos = pm.queryIntentActivities(main, 0);
            if (!infos.isEmpty()) return infos.get(0).activityInfo.name;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Converts the app the user was in into a large freeform window so it stays fully
     * interactive while smaller freeform windows are visible.
     */
    private void convertUnderlyingToFreeform() {
        try {
            if (lastForegroundPkg == null) return;
            if (lastForegroundPkg.equals(getPackageName())) return;
            if (find(lastForegroundPkg) != null) return;
            if (lastForegroundPkg.contains("launcher")) return;
            if (lastForegroundPkg.equals(convertedPkg)) return;
            String activity = launcherActivityFor(lastForegroundPkg);
            if (activity == null) return;
            Freeform.launchAt(this, lastForegroundPkg, activity, Freeform.boundsForBase(this), false);
            convertedPkg = lastForegroundPkg;
            convertedActivity = activity;
            convertedUnderlyingPackage = lastForegroundPkg;
            prefs.edit()
                    .putString(PREF_UNDERLYING_PKG, convertedPkg)
                    .putString(PREF_UNDERLYING_ACT, convertedActivity)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    /** Called by the accessibility watchdog when the underlying app was minimized. */
    private void restoreUnderlyingIfMinimized() {
        if (convertedPkg == null || convertedActivity == null) return;
        long now = System.currentTimeMillis();
        if (now - lastUnderlyingRestore < 1500) return;
        try {
            Freeform.launchAt(this, convertedPkg, convertedActivity,
                    Freeform.boundsForBase(this), false);
            lastUnderlyingRestore = now;
        } catch (Throwable ignored) {
        }
    }

    private void restoreConvertedIfNeeded() {
        if (convertedPkg == null || convertedActivity == null) return;
        if (!sessions.isEmpty()) return;
        try {
            Freeform.launchFullscreen(this, convertedPkg, convertedActivity);
        } catch (Throwable ignored) {
        }
        convertedPkg = null;
        convertedActivity = null;
        convertedUnderlyingPackage = null;
        prefs.edit()
                .remove(PREF_UNDERLYING_PKG)
                .remove(PREF_UNDERLYING_ACT)
                .apply();
    }

    /* -------------------------- launch / close ------------------------- */

    private void launchByPackage(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            main.setPackage(pkg);
            List<ResolveInfo> infos = pm.queryIntentActivities(main, 0);
            if (infos.isEmpty()) {
                main = new Intent(Intent.ACTION_MAIN);
                main.setPackage(pkg);
                infos = pm.queryIntentActivities(main, 0);
            }
            if (infos.isEmpty()) return;
            ResolveInfo ri = infos.get(0);
            launchApp(pkg, ri.activityInfo.name, ri.loadLabel(pm).toString());
        } catch (Throwable t) {
            Toast.makeText(this, "Launch failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void launchApp(String pkg, String activity, String label) {
        hidePicker();
        try {
            Session existing = find(pkg);
            if (existing != null) {
                bringToFront(existing);
                return;
            }
            if (sessions.size() >= 12) {
                Toast.makeText(this, "Maximum 12 floating apps", Toast.LENGTH_SHORT).show();
                return;
            }
            int screenW = getResources().getDisplayMetrics().widthPixels;
            Session s = new Session(pkg, activity, label, sessions.size(), iconFor(pkg, activity));
            s.bounds = Freeform.boundsForSlot(this, s.index);
            sessions.add(s);
            createBubbleFor(s);
            s.lp.x = Math.max(4, 20 + (s.index % 3) * 72);
            s.lp.y = Math.min(600, 380 + (s.index / 3) * 72);
            wm.addView(s.bubble, s.lp);
            updateCount();
            saveSessions();
            bringToFront(s);
        } catch (Throwable t) {
            Toast.makeText(this, "Launch error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private Session find(String pkg) {
        for (Session s : sessions) {
            if (s.pkg.equals(pkg)) return s;
        }
        return null;
    }

    private boolean moveExistingTaskToFront(Session s) {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) return false;
            for (ActivityManager.AppTask task : am.getAppTasks()) {
                ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                if (info == null || info.baseIntent == null
                        || info.baseIntent.getComponent() == null) continue;
                if (s.pkg.equals(info.baseIntent.getComponent().getPackageName())) {
                    task.moveToFront();
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private void bringToFront(Session s) {
        try {
            if (s.bounds == null) s.bounds = Freeform.boundsForSlot(this, s.index);
            Freeform.launchAt(this, s.pkg, s.activity, s.bounds);
        } catch (Throwable t) {
            Toast.makeText(this, "Open failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Moves / resizes an already-running freeform task by re-launching it at new bounds. */
    private void repositionAt(Session s, Rect target, boolean behind) {
        try {
            int sw = getResources().getDisplayMetrics().widthPixels;
            int sh = getResources().getDisplayMetrics().heightPixels;
            int left = Math.max(0, Math.min(target.left, sw - 80));
            int top = Math.max(statusBarHeight(), Math.min(target.top, sh - 120));
            int right = Math.max(left + 160, Math.min(target.right, sw));
            int bottom = Math.max(top + 200, Math.min(target.bottom, sh));
            s.bounds = new Rect(left, top, right, bottom);
            Freeform.launchAt(this, s.pkg, s.activity, s.bounds, behind);
        } catch (Throwable t) {
            Toast.makeText(this, "Move failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private int statusBarHeight() {
        try {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) return getResources().getDimensionPixelSize(id);
        } catch (Throwable ignored) {
        }
        return 70;
    }

    /** Double-tap a bubble to cycle its window between small / medium / large. */
    private void cycleSize(Session s) {
        if (s.bounds == null) s.bounds = Freeform.boundsForSlot(this, s.index);
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int[] widths = {Math.min(300, sw - 40), Math.min(380, sw - 40), Math.min(520, sw - 40)};
        int[] heights = {Math.min(480, sh - 160), Math.min(640, sh - 160), Math.min(800, sh - 160)};
        int step = (s.index + 1) % 3;
        Rect b = s.bounds;
        Rect target = new Rect(b.left, b.top, b.left + widths[step], b.top + heights[step]);
        repositionAt(s, target, false);
        s.index = step;
    }

    private void createBubbleFor(final Session s) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new CircularIconDrawable(
                s.icon == null ? new ColorDrawable(Color.parseColor("#607D8B")) : s.icon, 64));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                60, 60,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;

        s.bubble = iv;
        s.lp = lp;

        iv.setOnTouchListener(dragTouch(lp, new Runnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                if (now - s.lastTap < 350) {
                    s.lastTap = 0;
                    cycleSize(s);
                } else {
                    s.lastTap = now;
                    bringToFront(s);
                }
            }
        }, new Runnable() {
            @Override
            public void run() {
                if (isOverCloseZone(s.lp) || isOffScreen(s.lp)) {
                    closeSession(s);
                } else {
                    saveSessions();
                }
            }
        }, true));
    }

    private void updateBubbles(String foregroundPkg) {
        for (Session s : sessions) {
            if (s.bubble == null) continue;
            boolean isForeground = foregroundPkg != null && foregroundPkg.equals(s.pkg);
            s.bubble.setVisibility(View.VISIBLE);
            s.bubble.setAlpha(isForeground ? 0.45f : 1f);
        }
    }

    private void closeSession(Session s) {
        try {
            sessions.remove(s);
            if (s.bubble != null) {
                try {
                    wm.removeView(s.bubble);
                } catch (Throwable ignored) {
                }
                s.bubble = null;
            }
            finishTask(s.pkg);
            updateCount();
            saveSessions();
            restoreConvertedIfNeeded();
            postUndo(s.pkg, s.label);
        } catch (Throwable ignored) {
        }
    }

    private void finishTask(String pkg) {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) return;
            for (ActivityManager.AppTask task : am.getAppTasks()) {
                ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                if (info == null || info.baseIntent == null
                        || info.baseIntent.getComponent() == null) continue;
                if (pkg.equals(info.baseIntent.getComponent().getPackageName())) {
                    task.finishAndRemoveTask();
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public void closeAll() {
        for (Session s : sessions) {
            if (s.bubble != null) {
                try {
                    wm.removeView(s.bubble);
                } catch (Throwable ignored) {
                }
            }
        }
        sessions.clear();
        updateCount();
        saveSessions();
        restoreConvertedIfNeeded();
        hidePicker();
        setCloseZoneVisible(false);
        Toast.makeText(this, "All bubbles removed", Toast.LENGTH_SHORT).show();
    }

    public int sessionCount() {
        return sessions.size();
    }

    @Override
    public void onDestroy() {
        serviceRunning = false;
        try {
            unregisterReceiver(fgReceiver);
        } catch (Throwable ignored) {
        }
        hidePicker();
        if (addBubble != null) {
            try {
                wm.removeView(addBubble);
            } catch (Throwable ignored) {
            }
            addBubble = null;
        }
        if (closeZone != null) {
            try {
                wm.removeView(closeZone);
            } catch (Throwable ignored) {
            }
            closeZone = null;
        }
        for (Session s : sessions) {
            if (s.bubble != null) {
                try {
                    wm.removeView(s.bubble);
                } catch (Throwable ignored) {
                }
            }
        }
        sessions.clear();
        updateCount();
        super.onDestroy();
    }
}
