package com.saif.fastlauncher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.telephony.SmsManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SmsActivity extends Activity {

    private static final int REQ_SMS = 201;

    static class SmsThread {
        String address;
        String displayName;
        String snippet;
        long date;
    }

    static class SmsMsg {
        String body;
        long date;
        int type;
    }

    private final List<SmsThread> threads = new ArrayList<>();
    private final List<SmsMsg> threadMsgs = new ArrayList<>();
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Map<String, String> contactMap = null;

    private ListView threadListView;
    private LinearLayout chatPanel;
    private ListView msgListView;
    private EditText replyBox;
    private TextView titleView;
    private TextView newBtn;
    private String activeAddress = null;
    private ThreadAdapter threadAdapter;
    private MsgAdapter msgAdapter;
    private final SimpleDateFormat fmt = new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());

        if (checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.READ_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.READ_CONTACTS
            }, REQ_SMS);
        } else {
            loadThreads();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        if (req == REQ_SMS && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
            loadThreads();
        } else {
            Toast.makeText(this, "SMS permission needed", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (chatPanel != null && chatPanel.getVisibility() == View.VISIBLE) {
            showInbox();
            return;
        }
        super.onBackPressed();
    }

    int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private View buildUi() {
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
        back.setPadding(dp(6), dp(4), dp(12), dp(4));
        back.setOnClickListener(v -> onBackPressed());
        header.addView(back);

        titleView = new TextView(this);
        titleView.setText("Messages");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(titleView);

        newBtn = new TextView(this);
        newBtn.setText("+ New");
        newBtn.setTextColor(Color.parseColor("#00E6C3"));
        newBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        newBtn.setTypeface(Typeface.DEFAULT_BOLD);
        newBtn.setPadding(dp(10), dp(4), dp(6), dp(4));
        newBtn.setOnClickListener(v -> promptNewSms());
        header.addView(newBtn);

        root.addView(header);

        threadListView = new ListView(this);
        threadListView.setDividerHeight(1);
        threadAdapter = new ThreadAdapter(this, threads, fmt);
        threadListView.setAdapter(threadAdapter);
        threadListView.setOnItemClickListener((p, v, pos, id) -> openThread(threads.get(pos)));
        root.addView(threadListView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        chatPanel = new LinearLayout(this);
        chatPanel.setOrientation(LinearLayout.VERTICAL);
        chatPanel.setVisibility(View.GONE);

        msgListView = new ListView(this);
        msgListView.setDivider(null);
        msgListView.setStackFromBottom(true);
        msgAdapter = new MsgAdapter(this, threadMsgs, fmt);
        msgListView.setAdapter(msgAdapter);
        chatPanel.addView(msgListView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackgroundColor(Color.parseColor("#111620"));
        inputBar.setPadding(dp(10), dp(8), dp(10), dp(8));

        replyBox = new EditText(this);
        replyBox.setHint("Type SMS...");
        replyBox.setHintTextColor(Color.parseColor("#64748B"));
        replyBox.setTextColor(Color.WHITE);
        replyBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        replyBox.setBackgroundColor(Color.parseColor("#1A2230"));
        replyBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        inputBar.addView(replyBox, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView sendBtn = new TextView(this);
        sendBtn.setText("Send");
        sendBtn.setTextColor(Color.parseColor("#0A0D12"));
        sendBtn.setBackgroundColor(Color.parseColor("#00E6C3"));
        sendBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sendBtn.setTypeface(Typeface.DEFAULT_BOLD);
        sendBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(8);
        sendBtn.setOnClickListener(v -> sendReply());
        inputBar.addView(sendBtn, slp);

        chatPanel.addView(inputBar);
        root.addView(chatPanel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        return root;
    }

    private void showInbox() {
        activeAddress = null;
        chatPanel.setVisibility(View.GONE);
        threadListView.setVisibility(View.VISIBLE);
        newBtn.setVisibility(View.VISIBLE);
        titleView.setText("Messages");
        loadThreads();
    }

    private Map<String, String> loadContactMapOnce() {
        if (contactMap != null) return contactMap;
        Map<String, String> m = new HashMap<>();
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            try (Cursor c = getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    }, null, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        String num = c.getString(0);
                        String name = c.getString(1);
                        if (num != null && name != null) {
                            String digits = num.replaceAll("[^0-9]", "");
                            if (digits.length() >= 7) {
                                m.put(digits.substring(digits.length() - 7), name);
                            }
                            m.put(num.trim(), name);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        contactMap = m;
        return m;
    }

    private String fastLookup(Map<String, String> cmap, String addr) {
        String hit = cmap.get(addr);
        if (hit != null) return hit;
        String digits = addr.replaceAll("[^0-9]", "");
        if (digits.length() >= 7) {
            hit = cmap.get(digits.substring(digits.length() - 7));
            if (hit != null) return hit;
        }
        return addr;
    }

    private void loadThreads() {
        pool.execute(() -> {
            Map<String, String> cmap = loadContactMapOnce();
            Map<String, SmsThread> map = new LinkedHashMap<>();
            ContentResolver cr = getContentResolver();
            try (Cursor c = cr.query(Uri.parse("content://sms"),
                    new String[]{"address", "body", "date"},
                    null, null, "date DESC LIMIT 200")) {
                if (c != null) {
                    while (c.moveToNext()) {
                        String addr = c.getString(0);
                        if (addr == null || addr.trim().isEmpty()) continue;
                        if (!map.containsKey(addr)) {
                            SmsThread t = new SmsThread();
                            t.address = addr;
                            t.displayName = fastLookup(cmap, addr);
                            t.snippet = c.getString(1);
                            t.date = c.getLong(2);
                            map.put(addr, t);
                        }
                    }
                }
            } catch (Exception ignored) {}
            List<SmsThread> built = new ArrayList<>(map.values());
            mainHandler.post(() -> {
                threads.clear();
                threads.addAll(built);
                threadAdapter.notifyDataSetChanged();
            });
        });
    }

    private void openThread(SmsThread t) {
        activeAddress = t.address;
        titleView.setText(t.displayName);
        newBtn.setVisibility(View.GONE);
        threadListView.setVisibility(View.GONE);
        chatPanel.setVisibility(View.VISIBLE);
        threadMsgs.clear();
        msgAdapter.notifyDataSetChanged();

        pool.execute(() -> {
            List<SmsMsg> loaded = new ArrayList<>();
            try (Cursor c = getContentResolver().query(Uri.parse("content://sms"),
                    new String[]{"body", "date", "type"},
                    "address=?", new String[]{t.address}, "date ASC LIMIT 100")) {
                if (c != null) {
                    while (c.moveToNext()) {
                        SmsMsg m = new SmsMsg();
                        m.body = c.getString(0);
                        m.date = c.getLong(1);
                        m.type = c.getInt(2);
                        loaded.add(m);
                    }
                }
            } catch (Exception ignored) {}
            mainHandler.post(() -> {
                if (t.address.equals(activeAddress)) {
                    threadMsgs.clear();
                    threadMsgs.addAll(loaded);
                    msgAdapter.notifyDataSetChanged();
                    if (!threadMsgs.isEmpty()) msgListView.setSelection(threadMsgs.size() - 1);
                }
            });
        });
    }

    private void sendReply() {
        if (activeAddress == null) return;
        String txt = replyBox.getText().toString().trim();
        if (txt.isEmpty()) return;
        try {
            SmsManager sm = SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(txt);
            sm.sendMultipartTextMessage(activeAddress, null, parts, null, null);
            SmsMsg m = new SmsMsg();
            m.body = txt;
            m.date = System.currentTimeMillis();
            m.type = 2;
            threadMsgs.add(m);
            msgAdapter.notifyDataSetChanged();
            msgListView.setSelection(threadMsgs.size() - 1);
            replyBox.setText("");
            Toast.makeText(this, "SMS Sent", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Send failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void promptNewSms() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(4));

        EditText numEt = new EditText(this);
        numEt.setHint("Phone number (e.g. 03001234567)");
        box.addView(numEt);

        EditText msgEt = new EditText(this);
        msgEt.setHint("Message text");
        box.addView(msgEt);

        new AlertDialog.Builder(this)
                .setTitle("New SMS")
                .setView(box)
                .setPositiveButton("Send", (d, w) -> {
                    String num = numEt.getText().toString().trim();
                    String msg = msgEt.getText().toString().trim();
                    if (!num.isEmpty() && !msg.isEmpty()) {
                        try {
                            SmsManager.getDefault().sendTextMessage(num, null, msg, null, null);
                            Toast.makeText(this, "SMS Sent", Toast.LENGTH_SHORT).show();
                            loadThreads();
                        } catch (Exception e) {
                            Toast.makeText(this, "Send failed", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}

class ThreadAdapter extends BaseAdapter {
    private final SmsActivity ctx;
    private final List<SmsActivity.SmsThread> list;
    private final SimpleDateFormat fmt;

    ThreadAdapter(SmsActivity c, List<SmsActivity.SmsThread> l, SimpleDateFormat f) {
        this.ctx = c; this.list = l; this.fmt = f;
    }

    @Override public int getCount() { return list.size(); }
    @Override public Object getItem(int p) { return list.get(p); }
    @Override public long getItemId(int p) { return p; }

    @Override
    public View getView(int p, View cv, ViewGroup parent) {
        SmsActivity.SmsThread t = list.get(p);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(ctx.dp(14), ctx.dp(10), ctx.dp(14), ctx.dp(10));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView name = new TextView(ctx);
        name.setText(t.displayName);
        name.setTextColor(Color.parseColor("#F1F5F9"));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(name);

        TextView dt = new TextView(ctx);
        dt.setText(fmt.format(new Date(t.date)));
        dt.setTextColor(Color.parseColor("#64748B"));
        dt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        top.addView(dt);
        row.addView(top);

        TextView snip = new TextView(ctx);
        snip.setText(t.snippet);
        snip.setTextColor(Color.parseColor("#94A3B8"));
        snip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        snip.setMaxLines(2);
        row.addView(snip);

        return row;
    }
}

class MsgAdapter extends BaseAdapter {
    private final SmsActivity ctx;
    private final List<SmsActivity.SmsMsg> list;
    private final SimpleDateFormat fmt;

    MsgAdapter(SmsActivity c, List<SmsActivity.SmsMsg> l, SimpleDateFormat f) {
        this.ctx = c; this.list = l; this.fmt = f;
    }

    @Override public int getCount() { return list.size(); }
    @Override public Object getItem(int p) { return list.get(p); }
    @Override public long getItemId(int p) { return p; }

    @Override
    public View getView(int p, View cv, ViewGroup parent) {
        SmsActivity.SmsMsg m = list.get(p);
        boolean sent = (m.type == 2);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(sent ? Gravity.END : Gravity.START);
        wrap.setPadding(ctx.dp(10), ctx.dp(4), ctx.dp(10), ctx.dp(4));

        LinearLayout bubble = new LinearLayout(ctx);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackgroundColor(Color.parseColor(sent ? "#0F3D36" : "#161D29"));
        bubble.setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8));

        TextView body = new TextView(ctx);
        body.setText(m.body);
        body.setTextColor(Color.parseColor("#F1F5F9"));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        bubble.addView(body);

        TextView dt = new TextView(ctx);
        dt.setText(fmt.format(new Date(m.date)));
        dt.setTextColor(Color.parseColor("#64748B"));
        dt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        bubble.addView(dt);

        wrap.addView(bubble);
        return wrap;
    }
}
