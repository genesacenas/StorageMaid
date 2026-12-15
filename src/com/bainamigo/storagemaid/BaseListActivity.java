package com.bainamigo.storagemaid;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Template for every "scan, tick, act" screen.
 * A child class only says WHAT to scan and (optionally) WHAT the action does.
 * Think of it as the parent class in the "functions, procedures and objects" step.
 */
public abstract class BaseListActivity extends Activity {

    protected final List<ScanItem> items = new ArrayList<>();
    protected final Handler ui = new Handler(Looper.getMainLooper());

    private TextView status;
    private ProgressBar spin;
    private Button action;
    private CheckBox all;
    private ItemAdapter adapter;
    private boolean busy;
    private boolean scannedOnce;
    private String note = "";

    // ---- what a child class provides ---------------------------------
    protected abstract String screenTitle();
    protected abstract String intro();
    protected abstract String actionLabel();
    protected abstract Scanners.Result scan(Scanners.Progress p);

    // ---- optional hooks ----------------------------------------------
    protected boolean needsStorage() { return true; }

    /** Default action: delete the ticked files/folders. Returns bytes freed. */
    protected long perform(List<ScanItem> sel, Scanners.Progress p) {
        long freed = 0;
        for (ScanItem it : sel) {
            if (it.file == null) continue;
            p.update("Deleting " + it.title);
            freed += Util.delete(it.file, it.keepRoot);
        }
        return freed;
    }

    protected String confirmText(int n, long bytes) {
        return actionLabel() + " for " + n + " item(s), " + Util.fmt(bytes) + "?";
    }

    protected String doneText(long freed) {
        return "Done. Freed " + Util.fmt(freed);
    }

    protected boolean onItemLongClick(ScanItem it) { return false; }

    // ---- UI ----------------------------------------------------------
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(screenTitle());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView intro = text(intro(), 13, Color.DKGRAY);
        intro.setPadding(dp(16), dp(12), dp(16), dp(4));
        status = text("", 13, 0xFF1B9E5A);
        status.setPadding(dp(16), dp(4), dp(16), dp(4));

        spin = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        spin.setIndeterminate(true);
        spin.setVisibility(View.GONE);

        all = new CheckBox(this);
        all.setText("Select all");
        all.setPadding(dp(8), 0, dp(8), 0);
        all.setOnCheckedChangeListener((v, on) -> {
            if (!v.isPressed()) return;
            for (ScanItem i : items) if (i.selectable) i.checked = on;
            adapter.notifyDataSetChanged();
            refresh();
        });

        ListView list = new ListView(this);
        adapter = new ItemAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            ScanItem it = items.get(pos);
            if (!it.selectable) return;
            it.checked = !it.checked;
            adapter.notifyDataSetChanged();
            refresh();
        });
        list.setOnItemLongClickListener((parent, view, pos, id) -> onItemLongClick(items.get(pos)));

        action = new Button(this);
        action.setText(actionLabel());
        action.setEnabled(false);
        action.setOnClickListener(v -> onActionClicked(selected()));

        root.addView(intro);
        root.addView(status);
        root.addView(spin, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(all);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(action, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (busy) return;
        if (needsStorage() && !Util.hasAccess(this)) {
            status.setText("Storage access is needed. Go back and tap \"Grant storage access\" on the dashboard.");
            return;
        }
        if (!scannedOnce) startScan();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Rescan").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1 && !busy) startScan();
        return true;
    }

    // ---- work on background threads ----------------------------------
    protected void rescan() { startScan(); }

    private void setBusy(boolean b) {
        busy = b;
        spin.setVisibility(b ? View.VISIBLE : View.GONE);
        action.setEnabled(false);
    }

    private final Scanners.Progress progress = new Scanners.Progress() {
        @Override public void update(final String m) {
            ui.post(new Runnable() {
                @Override public void run() { status.setText(m); }
            });
        }
    };

    private void startScan() {
        setBusy(true);
        status.setText("Scanning ...");
        new Thread(() -> {
            Scanners.Result r;
            try {
                r = scan(progress);
            } catch (Throwable t) {
                r = new Scanners.Result();
                r.note = "Scan failed: " + t;
            }
            final Scanners.Result fr = r;
            ui.post(() -> {
                items.clear();
                items.addAll(fr.items);
                note = fr.note == null ? "" : fr.note;
                scannedOnce = true;
                all.setChecked(false);
                adapter.notifyDataSetChanged();
                setBusy(false);
                refresh();
            });
        }).start();
    }

    protected void onActionClicked(final List<ScanItem> sel) {
        if (sel.isEmpty()) {
            Toast.makeText(this, "Nothing selected", Toast.LENGTH_SHORT).show();
            return;
        }
        long bytes = 0;
        for (ScanItem i : sel) bytes += i.size;
        new AlertDialog.Builder(this)
                .setMessage(confirmText(sel.size(), bytes))
                .setPositiveButton(actionLabel(), (d, w) -> runAction(sel))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runAction(final List<ScanItem> sel) {
        setBusy(true);
        new Thread(() -> {
            long freed = 0;
            try {
                freed = perform(sel, progress);
            } catch (Throwable t) {
                // keep going: we rescan below and show what is really left
            }
            final long f = freed;
            ui.post(() -> {
                Toast.makeText(this, doneText(f), Toast.LENGTH_LONG).show();
                startScan();
            });
        }).start();
    }

    protected List<ScanItem> selected() {
        List<ScanItem> out = new ArrayList<>();
        for (ScanItem i : items) if (i.selectable && i.checked) out.add(i);
        return out;
    }

    private void refresh() {
        int n = 0;
        long s = 0;
        for (ScanItem i : items) {
            if (i.selectable && i.checked) {
                n++;
                s += i.size;
            }
        }
        StringBuilder sb = new StringBuilder();
        if (!note.isEmpty()) sb.append(note).append('\n');
        if (items.isEmpty()) sb.append("Nothing found.");
        else sb.append(n).append(" selected, ").append(Util.fmt(s));
        status.setText(sb.toString());
        action.setText(n > 0 ? actionLabel() + " (" + Util.fmt(s) + ")" : actionLabel());
        action.setEnabled(!busy && n > 0);
    }

    // ---- small view helpers ------------------------------------------
    protected int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    protected TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private class ItemAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View cv, ViewGroup parent) {
            Holder h;
            if (cv == null) {
                LinearLayout row = new LinearLayout(BaseListActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));

                h = new Holder();
                h.cb = new CheckBox(BaseListActivity.this);
                h.cb.setFocusable(false);
                h.cb.setClickable(false);

                LinearLayout col = new LinearLayout(BaseListActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                h.title = text("", 15, Color.BLACK);
                h.title.setTypeface(Typeface.DEFAULT_BOLD);
                h.title.setSingleLine(true);
                h.title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                h.sub = text("", 12, Color.GRAY);
                h.sub.setMaxLines(3);
                h.sub.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                col.addView(h.title);
                col.addView(h.sub);

                h.size = text("", 13, 0xFF1B9E5A);
                h.size.setPadding(dp(8), 0, 0, 0);

                row.addView(h.cb);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(h.size);
                row.setTag(h);
                cv = row;
            } else {
                h = (Holder) cv.getTag();
            }
            ScanItem it = items.get(pos);
            h.cb.setVisibility(it.selectable ? View.VISIBLE : View.GONE);
            h.cb.setChecked(it.checked);
            h.title.setText(it.title);
            h.sub.setText(it.subtitle);
            h.size.setText(Util.fmt(it.size));
            return cv;
        }
    }

    private static class Holder {
        CheckBox cb;
        TextView title, sub, size;
    }
}
