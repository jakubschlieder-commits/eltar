package cz.eltar.mail;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Android's built-in persisted JobScheduler; no resident background process. */
public class MailJobService extends JobService {
    private static final int JOB_ID = 2093001;
    private static final long INTERVAL = 30 * 60 * 1000L;
    public static void ensureScheduled(Context c) {
        JobScheduler js = (JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        JobInfo existing = js.getPendingJob(JOB_ID);
        if (existing != null && existing.getIntervalMillis() == INTERVAL) return;
        if (existing != null) js.cancel(JOB_ID);
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, MailJobService.class))
                .setPeriodic(INTERVAL)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build();
        js.schedule(job);
    }

    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try { MailChecker.checkAll(getApplicationContext()); }
            finally { jobFinished(params, false); }
        }, "eltar-mail-periodic").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        // If Android stops the job, retry at the next opportunity.
        return true;
    }
}
