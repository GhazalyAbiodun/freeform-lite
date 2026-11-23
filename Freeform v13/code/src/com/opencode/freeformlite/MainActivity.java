package com.opencode.freeformlite;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Launcher + controls for the persistent floating service. */
public class MainActivity extends Activity {

    private final List<AppEntry> apps = new ArrayList<>();
    private FloatingService service;
    private TextView status;
    private SharedPreferences prefs;

    private static class AppEntry {
        final String label;
        final String pkg;
        final String activity;

        AppEntry(String label, String pkg, String activity) {
            this.label = label;
            this.pkg = pkg;
            this.activity = activity;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((FloatingService.LocalBinder) binder).getService();
            refreshStatus();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            refreshStatus();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("freeform_prefs", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        status = new TextView(this);
        status.setTextSize(13f);
        status.setTextColor(Color.parseColor("#333333"));
        status.setPadding(16, 10, 16, 10);
        root.addView(status, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView tip = new TextView(this);
        tip.setTextSize(11f);
        tip.setTextColor(Color.parseColor("#666666"));
        tip.setPadding(16, 0, 16, 8);
        tip.setText("Tip: tap a bubble to open it; drag to move the bubble. Resize via the window corner.");
        root.addView(tip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout row1 = buttonRow();
        final Button startBtn = button("Start service");
        final Button stopBtn = button("Stop service");
        final Button clearBtn = button("Clear bubbles");
        row1.addView(startBtn, weight());
        row1.addView(stopBtn, weight());
        row1.addView(clearBtn, weight());
        root.addView(row1, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout row2 = buttonRow();
        final Button bubbleBtn = button("Hide + bubble");
        final Button batteryBtn = button("Battery");
        final Button accessBtn = button("Accessibility");
        row2.addView(bubbleBtn, weight());
        row2.addView(batteryBtn, weight());
        row2.addView(accessBtn, weight());
        root.addView(row2, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        CheckBox auto = new CheckBox(this);
        auto.setText("Auto-start after reboot");
        auto.setChecked(prefs.getBoolean("autostart", true));
        auto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.edit().putBoolean("autostart", checked).apply();
                Toast.makeText(MainActivity.this,
                        "Auto-start " + (checked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            }
        });
        auto.setPadding(16, 4, 16, 4);
        root.addView(auto, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startService(new Intent(MainActivity.this, FloatingService.class));
                bindService(new Intent(MainActivity.this, FloatingService.class),
                        connection, BIND_AUTO_CREATE);
                Toast.makeText(MainActivity.this, "Service started", Toast.LENGTH_SHORT).show();
            }
        });

        stopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    unbindService(connection);
                } catch (Throwable ignored) {
                }
                service = null;
                stopService(new Intent(MainActivity.this, FloatingService.class));
                Toast.makeText(MainActivity.this, "Service stopped", Toast.LENGTH_SHORT).show();
                refreshStatus();
            }
        });

        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (service != null) service.closeAll();
                refreshStatus();
            }
        });

        bubbleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (service == null) return;
                if (service.isAddBubbleShown()) {
                    service.hideAddBubble();
                    bubbleBtn.setText("Show + bubble");
                } else {
                    service.showAddBubble();
                    bubbleBtn.setText("Hide + bubble");
                }
            }
        });

        batteryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                            Toast.makeText(MainActivity.this,
                                    "Battery optimization already OFF", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Intent i = new Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                        i.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    }
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this,
                            "Open Settings and disable battery optimization manually",
                            Toast.LENGTH_LONG).show();
                }
            }
        });

        accessBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "Open Settings manually",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });

        ListView list = new ListView(this);
        loadApps();
        list.setAdapter(new ArrayAdapter<AppEntry>(
                this, android.R.layout.simple_list_item_1, apps));
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppEntry app = apps.get(position);
                if (service == null) {
                    Toast.makeText(MainActivity.this,
                            "Start the service first", Toast.LENGTH_SHORT).show();
                    return;
                }
                service.launchApp(app.pkg, app.activity, app.label);
                refreshStatus();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        startService(new Intent(this, FloatingService.class));
        bindService(new Intent(this, FloatingService.class), connection, BIND_AUTO_CREATE);
    }

    private LinearLayout buttonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11f);
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        if (status == null) return;
        int count = service == null ? 0 : service.sessionCount();
        boolean overlay = Settings.canDrawOverlays(this);
        boolean battery = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            battery = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        }
        status.setText("Floating apps: " + count
                + "\nOverlay: " + (overlay ? "ON" : "OFF")
                + "   |   Battery: " + (battery ? "ON" : "OFF")
                + "   |   Service: " + (service != null ? "ON" : "OFF"));
    }

    private void loadApps() {
        apps.clear();
        try {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
            for (ResolveInfo ri : resolved) {
                apps.add(new AppEntry(ri.loadLabel(pm).toString(),
                        ri.activityInfo.packageName, ri.activityInfo.name));
            }
            Collections.sort(apps, new Comparator<AppEntry>() {
                @Override
                public int compare(AppEntry a, AppEntry b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
        } catch (Throwable t) {
            Toast.makeText(this, "Could not load apps", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            unbindService(connection);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
