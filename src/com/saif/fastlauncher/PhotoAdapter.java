package com.saif.fastlauncher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;

class PhotoAdapter extends BaseAdapter {
    private final GalleryActivity ctx;

    PhotoAdapter(GalleryActivity c) {
        this.ctx = c;
    }

    @Override public int getCount() { return ctx.photoUris.size(); }
    @Override public Object getItem(int pos) { return ctx.photoUris.get(pos); }
    @Override public long getItemId(int pos) { return pos; }

    @Override
    public View getView(int pos, View convertView, ViewGroup parent) {
        ImageView iv;
        int cellSize = ctx.getResources().getDisplayMetrics().widthPixels / 3 - ctx.dp(4);
        if (convertView == null) {
            iv = new ImageView(ctx);
            iv.setLayoutParams(new GridView.LayoutParams(cellSize, cellSize));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Color.parseColor("#141923"));
        } else {
            iv = (ImageView) convertView;
        }
        Uri uri = ctx.photoUris.get(pos);
        String key = uri.toString();
        iv.setTag(key);
        Bitmap cached = ctx.thumbCache.get(key);
        if (cached != null) {
            iv.setImageBitmap(cached);
        } else {
            iv.setImageBitmap(null);
            ctx.pool.execute(() -> {
                Bitmap bm = ctx.decodeSampled(uri, 240);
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
        return iv;
    }
}
