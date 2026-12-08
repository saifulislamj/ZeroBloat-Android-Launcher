package com.saif.fastlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class HomeStorage {
    private static final String PREF = "saif_home_prefs";
    private static final String KEY_ITEMS = "home_items_v3";

    private static final String DEFAULT_ITEMS =
            "builtin:dialer," +
            "builtin:sms," +
            "pkg:com.whatsapp.w4b," +
            "pkg:com.whatsapp," +
            "pkg:pk.com.telenor.phoenix," +
            "pkg:com.google.android.gm," +
            "builtin:camera," +
            "builtin:flash," +
            "pkg:com.opera.mini.native," +
            "builtin:gallery";

    static String getRawKey(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_ITEMS, DEFAULT_ITEMS);
    }

    static List<String> getItems(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_ITEMS, DEFAULT_ITEMS);
        List<String> list = new ArrayList<>();
        if (raw != null && !raw.trim().isEmpty()) {
            for (String s : raw.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) list.add(t);
            }
        }
        return list;
    }

    static void saveItems(Context ctx, List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(items.get(i));
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ITEMS, sb.toString())
                .apply();
    }

    static void addItem(Context ctx, String token) {
        List<String> items = getItems(ctx);
        if (!items.contains(token)) {
            items.add(token);
            saveItems(ctx, items);
        }
    }

    static void removeAt(Context ctx, int idx) {
        List<String> items = getItems(ctx);
        if (idx >= 0 && idx < items.size()) {
            items.remove(idx);
            saveItems(ctx, items);
        }
    }

    static void moveItem(Context ctx, int idx, int delta) {
        List<String> items = getItems(ctx);
        int target = idx + delta;
        if (idx >= 0 && idx < items.size() && target >= 0 && target < items.size()) {
            String tmp = items.get(idx);
            items.set(idx, items.get(target));
            items.set(target, tmp);
            saveItems(ctx, items);
        }
    }
}
