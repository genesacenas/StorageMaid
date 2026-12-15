package com.bainamigo.storagemaid;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.StatFs;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

/** Dashboard: storage summary, permission banner and one card per tool. */
public class MainActivity extends Activity {
    private TextView storageText, lastText;
    private ProgressBar storageBar;
    private LinearLayout banner;

    private static final String[][] TOOLS = {
            {"Leftovers", "Remove data left by uninstalled apps"},
            {"Caches and junk", "Clean app caches and temporary files"},
            {"Duplicate files", "Find identical files and keep one copy"},
            {"Storage analyzer", "See what uses your space"},
            {"Apps", "Manage installed apps, biggest first"},
            {"Compress photos", "Make large photos smaller"},
            {"Schedule", "Clean automatically in the background"},
    };
    private static final Class<?>[] TARGETS = {
            LeftoversActivity.class, CachesActivity.class, DuplicatesActivity.class,
            AnalyzerActivity.class, AppsActivity.class, CompressActivity.class,
            ScheduleActivity.class,
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("StorageMaid");
        int pad = dp(16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        storageText = new TextView(this);
        storageText.setTextSize(15);
        storageBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        storageBar.setMax(100);

        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        TextView why = new TextView(this);
        why.setText("StorageMaid needs access to all files to scan and clean storage.");
        why.setTextColor(0xFFB00020);
        Button grant = new Button(this);
        grant.setText("Grant storage access");
        grant.setOnClickListener(v -> requestAccess());
        banner.addView(why);
        banner.addView(grant);

        lastText = new TextView(this);
        lastText.setTextColor(Color.GRAY);
        lastText.setTextSize(12);

        root.addView(storageText);
        root.addView(storageBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(banner);
        root.addView(lastText);

        for (int i = 0; i < TOOLS.length; i++) {
            final Class<?> target = TARGETS[i];
            root.addView(card(TOOLS[i][0], TOOLS[i][1], new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, target));
                }
            }));
        }

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        StatFs sf = new StatFs(Util.root().getPath());
        long total = sf.getTotalBytes();
        long free = sf.getAvailableBytes();
        long used = total - free;
        storageText.setText("Used " + Util.fmt(used) + " of " + Util.fmt(total)
                + "  (" + Util.fmt(free) + " free)");
        storageBar.setProgress(total == 0 ? 0 : (int) (used * 100 / total));
        banner.setVisibility(Util.hasAccess(this) ? View.GONE : View.VISIBLE);

        long t = Util.prefs(this).getLong("last_run", 0);
        lastText.setText(t == 0 ? "" : "Last scheduled clean: "
                + DateFormat.getDateTimeInstance().format(new Date(t))
                + ", freed " + Util.fmt(Util.prefs(this).getLong("last_freed", 0)));
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } else {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
    }

    private View card(String title, String sub, View.OnClickListener click) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), 0xFFCCCCCC);
        c.setBackground(bg);
        c.setClickable(true);
        c.setOnClickListener(click);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.BLACK);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(Color.GRAY);
        c.addView(t);
        c.addView(s);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
