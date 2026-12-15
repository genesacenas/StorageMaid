package com.bainamigo.storagemaid;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Runs the scheduled clean-up in the background. */
public class CleanJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                Scanners.cleanNow(getApplicationContext());
                jobFinished(params, false);
            }
        }).start();
        return true;   // work continues on the thread above
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;   // ask the system to retry later
    }
}
