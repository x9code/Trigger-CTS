package dev.circle.trigger;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

import java.util.List;
import java.util.concurrent.TimeUnit;

// START_STICKY handles normal process death. This is a best-effort fallback if
// Android hasn't restarted us by the next scheduled check.
public final class RecoveryJob extends JobService {
    private static final int ID = 1;

    static boolean canRestart(Context context) {
        return allowed(Build.VERSION.SDK_INT,
                context.getSystemService(ActivityManager.class).isBackgroundRestricted(),
                context.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(context.getPackageName()));
    }

    static boolean allowed(int sdk, boolean restricted, boolean exempt) {
        // A scheduled job alone can't start a foreground service on Android 12+.
        return !restricted && (sdk < 31 || exempt);
    }

    static void schedule(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (!canRestart(context)) {
            cancel(context);
            return;
        }
        if (scheduler.getPendingJob(ID) != null) return;
        // Keep the fallback across reboots even if the boot receiver is delayed.
        JobInfo job = new JobInfo.Builder(ID,new ComponentName(context,RecoveryJob.class))
                .setPersisted(true).setPeriodic(TimeUnit.MINUTES.toMillis(15)).build();
        try {
            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS)
                Log.w("TriggerCTS","Android declined the recovery job");
        } catch (IllegalStateException | SecurityException denied) {
            Log.w("TriggerCTS","Cannot schedule recovery",denied);
        }
    }

    static void cancel(Context context) {
        context.getSystemService(JobScheduler.class).cancel(ID);
    }

    static ApplicationExitInfo lastExit(Context context) {
        if (Build.VERSION.SDK_INT < 30) return null;
        try {
            List<ApplicationExitInfo> exits = context.getSystemService(ActivityManager.class)
                    .getHistoricalProcessExitReasons(context.getPackageName(),0,1);
            return exits.isEmpty() ? null : exits.get(0);
        } catch (SecurityException denied) {
            Log.w("TriggerCTS","Process exit history unavailable",denied);
            return null;
        }
    }

    @android.annotation.TargetApi(30)
    static boolean shouldRetry(int reason) {
        return reason != ApplicationExitInfo.REASON_USER_REQUESTED
                && reason != ApplicationExitInfo.REASON_USER_STOPPED
                && reason != ApplicationExitInfo.REASON_CRASH
                && reason != ApplicationExitInfo.REASON_CRASH_NATIVE
                && reason != ApplicationExitInfo.REASON_ANR;
    }

    @Override public boolean onStartJob(JobParameters params) {
        if (!ShortcutService.keepActive(Shortcuts.prefs(this)) || !canRestart(this)) {
            cancel(this);
            return false;
        }
        if (ShortcutService.running) return false;
        if (Build.VERSION.SDK_INT >= 30) {
            ApplicationExitInfo exit = lastExit(this);
            if (exit != null && !shouldRetry(exit.getReason())) {
                // Respect Stop in Active apps and avoid restarting a crashing process.
                cancel(this);
                return false;
            }
        }
        ShortcutService.restore(this);
        return false;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
