package com.saif.fastlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {

    private TextView batteryText;
    private LinearLayout gridContainer;
    private LinearLayout flashCard;
    private TextView flashLabel;
    private ImageView flashIconView;
    private boolean isFlashOn = false;
    private String flashCameraId = null;
    private BroadcastReceiver batteryReceiver;

    void updateBattery(int pct, boolean charging) {
        if (batteryText != null) {
            batteryText.setText((charging ? "⚡ " : "") + pct + "%");
            batteryText.setTextColor(pct <= 20 ? Color.parseColor("#FF5C5C") : Color.parseColor("#00E6C3"));
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        batteryReceiver = new BatteryReceiver(this);
        initFlashCameraId();
        setContentView(buildUi());
    }

    private String lastRenderedKey = null;

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean needsRefresh = !HomeStorage.getRawKey(this).equals(lastRenderedKey);
        if (!needsRefresh) {
            PackageManager pm = getPackageManager();
            for (String tok : HomeStorage.getItems(this)) {
                if (tok.startsWith("pkg:")) {
                    try {
                        pm.getApplicationInfo(tok.substring(4), 0);
                    } catch (Exception e) {
                        needsRefresh = true;
                        break;
                    }
                }
            }
        }
        if (needsRefresh) {
            renderGrid();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
    }

    @Override
    public void onBackPressed() {
        // Stay on home screen
    }

    private int dp(int val) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0A0D12"));
        root.setPadding(dp(14), dp(20), dp(14), dp(12));

        // === TOP BAR: Clock + Date + Battery | + Add | Apps | Settings ===
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(14);
        root.addView(topBar, topLp);

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(Color.parseColor("#F1F5F9"));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        clock.setTypeface(Typeface.DEFAULT_BOLD);
        clockBox.addView(clock);

        LinearLayout dateBatRow = new LinearLayout(this);
        dateBatRow.setOrientation(LinearLayout.HORIZONTAL);
        dateBatRow.setGravity(Gravity.CENTER_VERTICAL);

        TextClock dateClock = new TextClock(this);
        dateClock.setFormat12Hour("EEE, MMM d");
        dateClock.setFormat24Hour("EEE, MMM d");
        dateClock.setTextColor(Color.parseColor("#94A3B8"));
        dateClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        dateBatRow.addView(dateClock);

        TextView dot = new TextView(this);
        dot.setText(" • ");
        dot.setTextColor(Color.parseColor("#475569"));
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        dateBatRow.addView(dot);

        batteryText = new TextView(this);
        batteryText.setText("--%");
        batteryText.setTextColor(Color.parseColor("#00E6C3"));
        batteryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        batteryText.setTypeface(Typeface.DEFAULT_BOLD);
        dateBatRow.addView(batteryText);

        clockBox.addView(dateBatRow);
        topBar.addView(clockBox);

        topBar.addView(makeTopPill("+ Add", "#00E6C3", v -> {
            Intent i = new Intent(this, AllAppsActivity.class);
            i.putExtra("pick_mode", true);
            startActivity(i);
        }));
        topBar.addView(makeSpacer(dp(6)));
        topBar.addView(makeTopPill("Apps", "#CBD5E1", v -> startActivity(new Intent(this, AllAppsActivity.class))));
        topBar.addView(makeSpacer(dp(6)));
        topBar.addView(makeTopPill("⚙", "#CBD5E1", v -> safeStart(new Intent(Settings.ACTION_SETTINGS))));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(gridContainer, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        renderGrid();
        return root;
    }

    private View makeSpacer(int widthPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(widthPx, dp(1)));
        return v;
    }

    private void renderGrid() {
        if (gridContainer == null) return;
        gridContainer.removeAllViews();
        flashCard = null;

        List<String> rawItems = HomeStorage.getItems(this);
        List<String> items = new java.util.ArrayList<>();
        PackageManager pm = getPackageManager();
        boolean cleaned = false;
        for (String tok : rawItems) {
            if (tok.startsWith("pkg:")) {
                try {
                    pm.getApplicationInfo(tok.substring(4), 0);
                    items.add(tok);
                } catch (Exception e) {
                    cleaned = true;
                }
            } else {
                items.add(tok);
            }
        }
        if (cleaned) HomeStorage.saveItems(this, items);
        lastRenderedKey = HomeStorage.getRawKey(this);
        int cardHeight = dp(92);

        for (int i = 0; i < items.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, cardHeight);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);

            View left = buildTileForToken(items.get(i), i);
            LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lpLeft.rightMargin = dp(4);
            row.addView(left, lpLeft);

            if (i + 1 < items.size()) {
                View right = buildTileForToken(items.get(i + 1), i + 1);
                LinearLayout.LayoutParams lpRight = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                lpRight.leftMargin = dp(4);
                row.addView(right, lpRight);
            } else {
                View empty = new View(this);
                LinearLayout.LayoutParams lpRight = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                lpRight.leftMargin = dp(4);
                row.addView(empty, lpRight);
            }
            gridContainer.addView(row);
        }
    }

    private View buildTileForToken(String token, int index) {
        View tile;
        if ("builtin:dialer".equals(token)) {
            tile = makeAppTile("Call", getDialerIcon(), v -> openDialer());
        } else if ("builtin:sms".equals(token)) {
            Drawable smsIcon = getPkgIcon("com.google.android.apps.messaging");
            tile = makeAppTile("Messages", smsIcon, v -> startActivity(new Intent(this, SmsActivity.class)));
        } else if ("builtin:camera".equals(token)) {
            tile = makeAppTile("Camera", getPkgIcon("com.transsion.camera", "com.android.camera2"), v -> openCamera());
        } else if ("builtin:flash".equals(token)) {
            flashCard = makeFlashTile();
            tile = flashCard;
        } else if ("builtin:gallery".equals(token)) {
            tile = makeAppTile("Gallery", makeGalleryIconDrawable(), v -> startActivity(new Intent(this, GalleryActivity.class)));
        } else if (token.startsWith("pkg:")) {
            String pkg = token.substring(4);
            String label = getFriendlyLabel(pkg);
            tile = makeAppTile(label, getPkgIcon(pkg), v -> openFirstInstalled(pkg));
        } else {
            tile = makeAppTile(token, null, v -> {});
        }

        tile.setOnLongClickListener(v -> {
            showTileOptions(index, token);
            return true;
        });
        return tile;
    }

    private void showTileOptions(int index, String token) {
        String name = token.startsWith("pkg:") ? getFriendlyLabel(token.substring(4)) : token.replace("builtin:", "");
        boolean isPkg = token.startsWith("pkg:");
        String[] opts = isPkg
                ? new String[]{"Move Up", "Move Down", "Remove from Home", "App Info (Cache / Force Stop)", "Uninstall App"}
                : new String[]{"Move Up", "Move Down", "Remove from Home"};
        new AlertDialog.Builder(this)
                .setTitle(name)
                .setItems(opts, (d, which) -> {
                    if (which == 0) HomeStorage.moveItem(this, index, -1);
                    else if (which == 1) HomeStorage.moveItem(this, index, 1);
                    else if (which == 2) HomeStorage.removeAt(this, index);
                    else if (isPkg && which == 3) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + token.substring(4))));
                    } else if (isPkg && which == 4) {
                        startActivity(new Intent(Intent.ACTION_DELETE,
                                Uri.parse("package:" + token.substring(4))));
                    }
                    renderGrid();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String getFriendlyLabel(String pkg) {
        if ("com.whatsapp.w4b".equals(pkg)) return "WhatsApp";
        if ("com.google.android.apps.messaging".equals(pkg)) return "Messages";
        if ("pk.com.telenor.phoenix".equals(pkg)) return "Easypaisa";
        if ("com.google.android.gm".equals(pkg)) return "Gmail";
        if ("com.opera.mini.native".equals(pkg)) return "Opera Mini";
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private TextView makeTopPill(String text, String colorHex, View.OnClickListener listener) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(colorHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(dp(10), dp(6), dp(10), dp(6));
        btn.setBackground(makeCardBg("#141923", "#232B3A", 16));
        btn.setOnClickListener(listener);
        return btn;
    }

    private LinearLayout makeAppTile(String title, Drawable icon, View.OnClickListener onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackground(makeCardBg("#141923", "#232B3A", 12));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);

        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(32), dp(32));
        ilp.bottomMargin = dp(6);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (icon != null) {
            iv.setImageDrawable(icon);
        } else {
            iv.setImageDrawable(makeFallbackBadge(title.isEmpty() ? "?" : title.substring(0, 1)));
        }
        card.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setSingleLine(true);
        card.addView(tv);

        return card;
    }

    private LinearLayout makeFlashTile() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackground(makeCardBg(isFlashOn ? "#261E0F" : "#141923", isFlashOn ? "#F59E0B" : "#232B3A", 12));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> toggleFlash());

        flashIconView = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(32), dp(32));
        ilp.bottomMargin = dp(6);
        flashIconView.setImageDrawable(makeFlashIconDrawable(isFlashOn));
        card.addView(flashIconView, ilp);

        flashLabel = new TextView(this);
        flashLabel.setText(isFlashOn ? "Flash: ON" : "Flashlight");
        flashLabel.setTextColor(Color.parseColor(isFlashOn ? "#FBBF24" : "#E2E8F0"));
        flashLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        flashLabel.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(flashLabel);

        return card;
    }

    private GradientDrawable makeCardBg(String fillHex, String strokeHex, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(fillHex));
        d.setStroke(dp(1), Color.parseColor(strokeHex));
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private void initFlashCameraId() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                Boolean hasFlash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    flashCameraId = id;
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private void toggleFlash() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null || flashCameraId == null) initFlashCameraId();
            if (cm != null && flashCameraId != null) {
                isFlashOn = !isFlashOn;
                cm.setTorchMode(flashCameraId, isFlashOn);
                if (flashIconView != null) flashIconView.setImageDrawable(makeFlashIconDrawable(isFlashOn));
                if (flashLabel != null) {
                    flashLabel.setText(isFlashOn ? "Flash: ON" : "Flashlight");
                    flashLabel.setTextColor(Color.parseColor(isFlashOn ? "#FBBF24" : "#E2E8F0"));
                }
                if (flashCard != null) {
                    flashCard.setBackground(makeCardBg(isFlashOn ? "#261E0F" : "#141923", isFlashOn ? "#F59E0B" : "#232B3A", 12));
                }
            } else {
                Toast.makeText(this, "Flashlight unavailable", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Flash error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void openDialer() {
        safeStart(new Intent(Intent.ACTION_DIAL));
    }

    private void openCamera() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.transsion.camera");
        if (i == null) i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
        safeStart(i);
    }

    private void openFirstInstalled(String... pkgs) {
        PackageManager pm = getPackageManager();
        for (String p : pkgs) {
            Intent i = pm.getLaunchIntentForPackage(p);
            if (i != null) {
                safeStart(i);
                return;
            }
        }
        Toast.makeText(this, "App not installed", Toast.LENGTH_SHORT).show();
    }

    private void safeStart(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open app", Toast.LENGTH_SHORT).show();
        }
    }

    private Drawable getDialerIcon() {
        try {
            PackageManager pm = getPackageManager();
            ResolveInfo ri = pm.resolveActivity(new Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null) return ri.loadIcon(pm);
        } catch (Exception ignored) {}
        return makeFallbackBadge("C");
    }

    private Drawable getPkgIcon(String... pkgs) {
        PackageManager pm = getPackageManager();
        for (String p : pkgs) {
            try { return pm.getApplicationIcon(p); } catch (Exception ignored) {}
        }
        return null;
    }

    private Drawable makeFlashIconDrawable(boolean on) {
        int sz = dp(32);
        Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor(on ? "#F59E0B" : "#1E293B"));
        c.drawCircle(sz / 2f, sz / 2f, sz / 2f, p);

        p.setColor(Color.parseColor(on ? "#0A0D12" : "#FBBF24"));
        Path bolt = new Path();
        bolt.moveTo(sz * 0.56f, sz * 0.20f);
        bolt.lineTo(sz * 0.34f, sz * 0.54f);
        bolt.lineTo(sz * 0.49f, sz * 0.54f);
        bolt.lineTo(sz * 0.44f, sz * 0.82f);
        bolt.lineTo(sz * 0.68f, sz * 0.46f);
        bolt.lineTo(sz * 0.52f, sz * 0.46f);
        bolt.close();
        c.drawPath(bolt, p);
        return new BitmapDrawable(getResources(), bm);
    }

    private Drawable makeGalleryIconDrawable() {
        int sz = dp(32);
        Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor("#0F766E"));
        c.drawRoundRect(new RectF(0, 0, sz, sz), sz * 0.25f, sz * 0.25f, p);

        p.setColor(Color.parseColor("#5EEAD4"));
        Path mtn = new Path();
        mtn.moveTo(sz * 0.16f, sz * 0.76f);
        mtn.lineTo(sz * 0.42f, sz * 0.42f);
        mtn.lineTo(sz * 0.62f, sz * 0.64f);
        mtn.lineTo(sz * 0.74f, sz * 0.52f);
        mtn.lineTo(sz * 0.86f, sz * 0.76f);
        mtn.close();
        c.drawPath(mtn, p);

        p.setColor(Color.parseColor("#FEF08A"));
        c.drawCircle(sz * 0.70f, sz * 0.30f, sz * 0.10f, p);
        return new BitmapDrawable(getResources(), bm);
    }

    private Drawable makeFallbackBadge(String ch) {
        int sz = dp(32);
        Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor("#1E293B"));
        c.drawCircle(sz / 2f, sz / 2f, sz / 2f, p);
        p.setColor(Color.WHITE);
        p.setTextSize(sz * 0.5f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(ch, sz / 2f, sz * 0.68f, p);
        return new BitmapDrawable(getResources(), bm);
    }
}
