package com.saif.fastlauncher;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

class AppItem {
    String label;
    String pkg;
    Drawable icon;
}

class AppListAdapter extends BaseAdapter {
    private final AllAppsActivity ctx;
    private final List<AppItem> list;

    AppListAdapter(AllAppsActivity c, List<AppItem> l) {
        this.ctx = c;
        this.list = l;
    }

    @Override public int getCount() { return list.size(); }
    @Override public Object getItem(int p) { return list.get(p); }
    @Override public long getItemId(int p) { return p; }

    @Override
    public View getView(int p, View cv, ViewGroup parent) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ctx.dp(14), ctx.dp(10), ctx.dp(14), ctx.dp(10));

        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(list.get(p).icon);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ctx.dp(32), ctx.dp(32));
        ilp.rightMargin = ctx.dp(14);
        row.addView(iv, ilp);

        TextView tv = new TextView(ctx);
        tv.setText(list.get(p).label);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(tv);
        return row;
    }
}
