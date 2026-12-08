package com.saif.fastlauncher;

import android.graphics.Bitmap;
import android.util.LruCache;

class ThumbCache extends LruCache<String, Bitmap> {
    ThumbCache() {
        super(8 * 1024 * 1024);
    }

    @Override
    protected int sizeOf(String key, Bitmap value) {
        return value.getByteCount();
    }
}
