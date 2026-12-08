package com.saif.fastlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AllAppsActivity extends Activity {

    private final List<AppItem> apps = new ArrayList<>();
    private AppListAdapter adapter;
    private boolean pickMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickMode = getIntent().getBooleanExtra("pick_mode", false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0A0D12"));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(14), dp(12), dp(10));
        header.setBackgroundColor(Color.parseColor("#111620"));

        TextView back = new TextView(this);
        back.setText("← Back");
        back.setTextColor(Color.parseColor("#00E6C3"));
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        back.setTypeface(Typeface.DEFAULT_BOLD);
        back.setPadding(dp(6), dp(4), dp(14), dp(4));
        back.setOnClickListener(v -> finish());
        header.addView(back);

        TextView title = new TextView(this);
        title.setText(pickMode ? "Tap App to Add" : "All Apps (Hold for Options)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);
        root.addView(header);

        ListView lv = new ListView(this);
        lv.setDividerHeight(1);
        adapter = new AppListAdapter(this, apps);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            AppItem item = apps.get(pos);
            if (pickMode) {
                HomeStorage.addItem(this, item.pkg);
                Toast.makeText(this, "Added " + item.label + " to Home", Toast.LENGTH_SHORT).show();
                finish();
            } else if (item.pkg.startsWith("pkg:")) {
                String pName = item.pkg.substring(4);
                Intent launch = getPackageManager().getLaunchIntentForPackage(pName);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                }
            }
        });
        if (!pickMode) {
            lv.setOnItemLongClickListener((parent, view, pos, id) -> {
                showAppOptions(apps.get(pos));
                return true;
            });
        }
        root.addView(lv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
    }

    private void loadApps() {
        apps.clear();
        PackageManager pm = getPackageManager();
        List<String> onHome = HomeStorage.getItems(this);

        if (pickMode) {
            if (!onHome.contains("builtin:dialer")) addBuiltinOption("Call (Dialer)", "builtin:dialer");
            if (!onHome.contains("builtin:sms")) addBuiltinOption("Messages (Instant SMS)", "builtin:sms");
            if (!onHome.contains("builtin:camera")) addBuiltinOption("Camera", "builtin:camera");
            if (!onHome.contains("builtin:flash")) addBuiltinOption("Flashlight (Toggle)", "builtin:flash");
            if (!onHome.contains("builtin:gallery")) addBuiltinOption("Gallery (Built-in)", "builtin:gallery");
        }

        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        List<AppItem> installed = new ArrayList<>();
        for (ResolveInfo ri : resolved) {
            if (getPackageName().equals(ri.activityInfo.packageName)) continue;
            String token = "pkg:" + ri.activityInfo.packageName;
            if (pickMode && onHome.contains(token)) continue;
            AppItem item = new AppItem();
            item.label = ri.loadLabel(pm).toString();
            item.pkg = token;
            item.icon = ri.loadIcon(pm);
            installed.add(item);
        }
        Collections.sort(installed, (a, b) -> a.label.compareToIgnoreCase(b.label));
        apps.addAll(installed);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void showAppOptions(AppItem item) {
        if (!item.pkg.startsWith("pkg:")) return;
        String pkgName = item.pkg.substring(4);
        boolean alreadyOnHome = HomeStorage.getItems(this).contains(item.pkg);

        List<String> opts = new ArrayList<>();
        if (!alreadyOnHome) opts.add("Add to Home");
        else opts.add("Remove from Home");
        opts.add("App Info (Cache / Force Stop)");
        opts.add("Uninstall App");

        new AlertDialog.Builder(this)
                .setTitle(item.label)
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    String chosen = opts.get(which);
                    if ("Add to Home".equals(chosen)) {
                        HomeStorage.addItem(this, item.pkg);
                        Toast.makeText(this, "Added to Home", Toast.LENGTH_SHORT).show();
                    } else if ("Remove from Home".equals(chosen)) {
                        List<String> cur = HomeStorage.getItems(this);
                        cur.remove(item.pkg);
                        HomeStorage.saveItems(this, cur);
                        Toast.makeText(this, "Removed from Home", Toast.LENGTH_SHORT).show();
                    } else if (chosen.startsWith("App Info")) {
                        Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + pkgName));
                        startActivity(info);
                    } else if ("Uninstall App".equals(chosen)) {
                        Intent del = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkgName));
                        startActivity(del);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addBuiltinOption(String label, String token) {
        AppItem item = new AppItem();
        item.label = label;
        item.pkg = token;
        item.icon = getPackageManager().getDefaultActivityIcon();
        apps.add(item);
    }

    int dp(int val) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }
}
