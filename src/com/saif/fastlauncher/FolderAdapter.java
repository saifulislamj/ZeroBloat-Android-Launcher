package com.saif.fastlauncher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

class FolderItem {
    String name;
    int count;
    Uri coverUri;
    List<Uri> uris;
}

class FolderAdapter extends BaseAdapter {
    private final GalleryActivity ctx;
    private final List<FolderItem> folders;

    FolderAdapter(GalleryActivity c, List<FolderItem> f) {
        this.ctx = c;
        this.folders = f;
    }

    @Override public int getCount() { return folders.size(); }
    @Override public Object getItem(int p) { return folders.get(p); }
    @Override public long getItemId(int p) { return p; }

    @Override
    public View getView(int p, View cv, ViewGroup parent) {
        FolderItem item = folders.get(p);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ctx.dp(12), ctx.dp(10), ctx.dp(12), ctx.dp(10));

        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(Color.parseColor("#141923"));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ctx.dp(56), ctx.dp(56));
        ilp.rightMargin = ctx.dp(14);
        row.addView(iv, ilp);

        if (item.coverUri != null) {
            String key = "cover:" + item.coverUri.toString();
            iv.setTag(key);
            Bitmap cached = ctx.thumbCache.get(key);
            if (cached != null) {
                iv.setImageBitmap(cached);
            } else {
                ctx.pool.execute(() -> {
                    Bitmap bm = ctx.decodeSampled(item.coverUri, 180);
                    if (bm != null) {
                        ctx.thumbCache.put(key, bm);
                        ctx.mainHandler.post(() -> {
                            if (key.equals(iv.getTag())) {
                                iv.setImageBitmap(bm);
                            }
                        });
                    }
                });
            }
        }

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView nameTv = new TextView(ctx);
        nameTv.setText(item.name);
        nameTv.setTextColor(Color.parseColor("#F1F5F9"));
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        info.addView(nameTv);

        TextView countTv = new TextView(ctx);
        countTv.setText(item.count + (item.count == 1 ? " photo" : " photos"));
        countTv.setTextColor(Color.parseColor("#94A3B8"));
        countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        info.addView(countTv);

        row.addView(info);

        TextView arrow = new TextView(ctx);
        arrow.setText("›");
        arrow.setTextColor(Color.parseColor("#475569"));
        arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        row.addView(arrow);

        return row;
    }
}
