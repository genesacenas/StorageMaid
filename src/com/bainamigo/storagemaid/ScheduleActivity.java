package com.bainamigo.storagemaid;

import android.app.Activity;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;

/** Turns the automatic cache clean-up on or off and picks how often it runs. */
public class ScheduleActivity extends Activity {
    static final int JOB_ID = 4242;

    private SharedPreferences sp;
    private TextView last;

    /** Reads the saved settings and (re)creates or cancels the background job. */
    static void apply(Context c) {
        SharedPreferences sp = Util.prefs(c);
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        js.cancel(JOB_ID);
        if (!sp.getBoolean("sched_on", false)) return;
        long day = 24L * 3600 * 1000;
        long every = "weekly".equals(sp.getString("sched_every", "daily")) ? 7 * day : day;
        JobInfo.Builder b = new JobInfo.Builder(JOB_ID, new ComponentName(c, CleanJobService.class))
                .setPeriodic(every)
                .setPersisted(true)
                .setRequiresCharging(sp.getBoolean("sched_charging", true));
        js.schedule(b.build());
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Schedule");
        sp = Util.prefs(this);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView info = new TextView(this);
        info.setText("Automatically empties app caches and removes temporary files.\n"
                + "Needs storage access. Android decides the exact time of day.");
        info.setTextColor(Color.DKGRAY);

        Switch on = new Switch(this);
        on.setText("Run automatically");
        on.setChecked(sp.getBoolean("sched_on", false));

        RadioGroup freq = new RadioGroup(this);
        final RadioButton daily = new RadioButton(this);
        daily.setText("Every day");
        daily.setId(View.generateViewId());
        final RadioButton weekly = new RadioButton(this);
        weekly.setText("Every week");
        weekly.setId(View.generateViewId());
        freq.addView(daily);
        freq.addView(weekly);
        if ("weekly".equals(sp.getString("sched_every", "daily"))) weekly.setChecked(true);
        else daily.setChecked(true);

        CheckBox charging = new CheckBox(this);
        charging.setText("Only while charging");
        charging.setChecked(sp.getBoolean("sched_charging", true));

        Button now = new Button(this);
        now.setText("Run now");

        last = new TextView(this);
        last.setTextColor(0xFF1B9E5A);

        on.setOnCheckedChangeListener((v, c) -> {
            sp.edit().putBoolean("sched_on", c).apply();
            apply(this);
        });
        freq.setOnCheckedChangeListener((g, id) -> {
            sp.edit().putString("sched_every", id == weekly.getId() ? "weekly" : "daily").apply();
            apply(this);
        });
        charging.setOnCheckedChangeListener((v, c) -> {
            sp.edit().putBoolean("sched_charging", c).apply();
            apply(this);
        });
        now.setOnClickListener(v -> {
            now.setEnabled(false);
            new Thread(() -> {
                final long freed = Scanners.cleanNow(getApplicationContext());
                runOnUiThread(() -> {
                    now.setEnabled(true);
                    Toast.makeText(this, freed < 0 ? "Grant storage access first"
                            : "Freed " + Util.fmt(freed), Toast.LENGTH_LONG).show();
                    showLast();
                });
            }).start();
        });

        root.addView(info);
        root.addView(on);
        root.addView(freq);
        root.addView(charging);
        root.addView(now);
        root.addView(last);
        setContentView(root);
        showLast();
    }

    private void showLast() {
        long t = sp.getLong("last_run", 0);
        if (t == 0) {
            last.setText("Not run yet.");
        } else {
            last.setText("Last clean: " + DateFormat.getDateTimeInstance().format(new Date(t))
                    + ", freed " + Util.fmt(sp.getLong("last_freed", 0)));
        }
    }
}
