package com.saif.fastlauncher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryActivity extends Activity {

    private static final int REQ_PERM = 101;
    final List<FolderItem> folders = new ArrayList<>();
    final List<Uri> photoUris = new ArrayList<>();
    final ExecutorService pool = Executors.newFixedThreadPool(2);
    final Handler mainHandler = new Handler(Looper.getMainLooper());
    final ThumbCache thumbCache = new ThumbCache();

    private ListView folderListView;
    private GridView gridView;
    private TextView titleView;
    private FrameLayout viewerOverlay;
    private ImageView fullImageView;
    private TextView viewerCounter;
    private int currentIndex = -1;
    private FolderItem currentFolder = null;
    private FolderAdapter folderAdapter;
    private PhotoAdapter photoAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());

        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_PERM);
        } else {
            loadPhotos();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_PERM && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadPhotos();
        } else {
            Toast.makeText(this, "Storage permission needed for Gallery", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
        thumbCache.evictAll();
    }

    @Override
    public void onBackPressed() {
        if (viewerOverlay != null && viewerOverlay.getVisibility() == View.VISIBLE) {
            viewerOverlay.setVisibility(View.GONE);
            fullImageView.setImageBitmap(null);
            return;
        }
        if (gridView != null && gridView.getVisibility() == View.VISIBLE) {
            showFolderList();
            return;
        }
        super.onBackPressed();
    }

    int dp(int val) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0A0D12"));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(14), dp(12), dp(10));
        header.setBackgroundColor(Color.parseColor("#111620"));

        TextView backBtn = new TextView(this);
        backBtn.setText("← Back");
        backBtn.setTextColor(Color.parseColor("#00E6C3"));
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        backBtn.setTypeface(Typeface.DEFAULT_BOLD);
        backBtn.setPadding(dp(6), dp(4), dp(14), dp(4));
        backBtn.setOnClickListener(v -> onBackPressed());
        header.addView(backBtn);

        titleView = new TextView(this);
        titleView.setText("Folders");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(titleView);
        main.addView(header);

        // Folder list view
        folderListView = new ListView(this);
        folderListView.setDividerHeight(1);
        folderAdapter = new FolderAdapter(this, folders);
        folderListView.setAdapter(folderAdapter);
        folderListView.setOnItemClickListener((parent, view, pos, id) -> openFolder(folders.get(pos)));
        main.addView(folderListView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Photo grid view (hidden initially)
        gridView = new GridView(this);
        gridView.setNumColumns(3);
        gridView.setHorizontalSpacing(dp(3));
        gridView.setVerticalSpacing(dp(3));
        gridView.setPadding(dp(3), dp(3), dp(3), dp(3));
        gridView.setVisibility(View.GONE);
        photoAdapter = new PhotoAdapter(this);
        gridView.setAdapter(photoAdapter);
        gridView.setOnItemClickListener((parent, view, pos, id) -> openViewer(pos));
        main.addView(gridView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(main, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Fullscreen viewer overlay
        viewerOverlay = new FrameLayout(this);
        viewerOverlay.setBackgroundColor(Color.BLACK);
        viewerOverlay.setVisibility(View.GONE);
        viewerOverlay.setClickable(true);

        fullImageView = new ImageView(this);
        fullImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        viewerOverlay.addView(fullImageView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout vTop = new LinearLayout(this);
        vTop.setOrientation(LinearLayout.HORIZONTAL);
        vTop.setGravity(Gravity.CENTER_VERTICAL);
        vTop.setBackgroundColor(Color.parseColor("#AA000000"));
        vTop.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView closeBtn = new TextView(this);
        closeBtn.setText("✕ Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setOnClickListener(v -> onBackPressed());
        vTop.addView(closeBtn);

        viewerCounter = new TextView(this);
        viewerCounter.setTextColor(Color.parseColor("#CBD5E1"));
        viewerCounter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        viewerCounter.setGravity(Gravity.END);
        vTop.addView(viewerCounter, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        viewerOverlay.addView(vTop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        LinearLayout vBot = new LinearLayout(this);
        vBot.setOrientation(LinearLayout.HORIZONTAL);
        vBot.setGravity(Gravity.CENTER);
        vBot.setBackgroundColor(Color.parseColor("#CC000000"));
        vBot.setPadding(dp(8), dp(12), dp(8), dp(16));

        vBot.addView(makeActionBtn("◀ Prev", "#E2E8F0", v -> stepPhoto(-1)));
        vBot.addView(makeActionBtn("Share", "#00E6C3", v -> shareCurrent()));
        vBot.addView(makeActionBtn("Delete", "#F87171", v -> confirmDeleteCurrent()));
        vBot.addView(makeActionBtn("Next ▶", "#E2E8F0", v -> stepPhoto(1)));

        viewerOverlay.addView(vBot, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        root.addView(viewerOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        return root;
    }

    private void showFolderList() {
        currentFolder = null;
        gridView.setVisibility(View.GONE);
        folderListView.setVisibility(View.VISIBLE);
        titleView.setText("Gallery (" + folders.size() + " folders)");
    }

    private void openFolder(FolderItem f) {
        currentFolder = f;
        photoUris.clear();
        photoUris.addAll(f.uris);
        photoAdapter.notifyDataSetChanged();
        folderListView.setVisibility(View.GONE);
        gridView.setVisibility(View.VISIBLE);
        titleView.setText(f.name + " (" + f.uris.size() + ")");
    }

    private TextView makeActionBtn(String label, String colorHex, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setOnClickListener(click);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }

    private void loadPhotos() {
        pool.execute(() -> {
            Map<String, FolderItem> map = new LinkedHashMap<>();
            List<Uri> allUris = new ArrayList<>();
            String[] proj = {
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            };
            try (Cursor c = getContentResolver().query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    proj, null, null, MediaStore.Images.Media.DATE_MODIFIED + " DESC")) {
                if (c != null) {
                    int idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    int bCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME);
                    while (c.moveToNext()) {
                        long id = c.getLong(idCol);
                        String bucket = c.getString(bCol);
                        if (bucket == null || bucket.trim().isEmpty()) bucket = "Other";
                        Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                        allUris.add(uri);
                        FolderItem fi = map.get(bucket);
                        if (fi == null) {
                            fi = new FolderItem();
                            fi.name = bucket;
                            fi.coverUri = uri;
                            fi.uris = new ArrayList<>();
                            map.put(bucket, fi);
                        }
                        fi.uris.add(uri);
                        fi.count = fi.uris.size();
                    }
                }
            } catch (Exception ignored) {}

            List<FolderItem> built = new ArrayList<>(map.values());
            Collections.sort(built, (a, b) -> {
                if (a.name.equalsIgnoreCase("Camera")) return -1;
                if (b.name.equalsIgnoreCase("Camera")) return 1;
                return Integer.compare(b.count, a.count);
            });

            if (!allUris.isEmpty()) {
                FolderItem all = new FolderItem();
                all.name = "All Photos";
                all.count = allUris.size();
                all.coverUri = allUris.get(0);
                all.uris = allUris;
                built.add(0, all);
            }

            mainHandler.post(() -> {
                folders.clear();
                folders.addAll(built);
                folderAdapter.notifyDataSetChanged();
                showFolderList();
            });
        });
    }

    private void openViewer(int idx) {
        if (idx < 0 || idx >= photoUris.size()) return;
        currentIndex = idx;
        viewerOverlay.setVisibility(View.VISIBLE);
        viewerCounter.setText((idx + 1) + " / " + photoUris.size());
        Uri uri = photoUris.get(idx);
        pool.execute(() -> {
            Bitmap bm = decodeSampled(uri, 1080);
            mainHandler.post(() -> {
                if (currentIndex == idx && bm != null) {
                    fullImageView.setImageBitmap(bm);
                }
            });
        });
    }

    private void stepPhoto(int delta) {
        int next = currentIndex + delta;
        if (next >= 0 && next < photoUris.size()) {
            openViewer(next);
        }
    }

    private void shareCurrent() {
        if (currentIndex < 0 || currentIndex >= photoUris.size()) return;
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("image/*");
        share.putExtra(Intent.EXTRA_STREAM, photoUris.get(currentIndex));
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Share photo"));
    }

    private void confirmDeleteCurrent() {
        if (currentIndex < 0 || currentIndex >= photoUris.size()) return;
        new AlertDialog.Builder(this)
                .setTitle("Delete Photo?")
                .setMessage("Permanently remove this photo?")
                .setPositiveButton("Delete", (d, w) -> {
                    try {
                        Uri u = photoUris.get(currentIndex);
                        int rows = getContentResolver().delete(u, null, null);
                        if (rows > 0) {
                            photoUris.remove(currentIndex);
                            if (currentFolder != null) {
                                currentFolder.uris.remove(u);
                                currentFolder.count = currentFolder.uris.size();
                                titleView.setText(currentFolder.name + " (" + currentFolder.count + ")");
                            }
                            photoAdapter.notifyDataSetChanged();
                            folderAdapter.notifyDataSetChanged();
                            if (photoUris.isEmpty()) {
                                viewerOverlay.setVisibility(View.GONE);
                                showFolderList();
                            } else {
                                openViewer(Math.min(currentIndex, photoUris.size() - 1));
                            }
                        } else {
                            Toast.makeText(this, "Could not delete photo", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Delete blocked by Android", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    Bitmap decodeSampled(Uri uri, int maxDim) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            int inSample = 1;
            int maxSrc = Math.max(opts.outWidth, opts.outHeight);
            while (maxSrc / inSample > maxDim) inSample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = inSample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream is2 = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(is2, null, opts);
            }
        } catch (Exception e) {
            return null;
        }
    }
}
