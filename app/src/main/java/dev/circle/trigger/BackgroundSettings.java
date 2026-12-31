package dev.circle.trigger;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;

final class BackgroundSettings {
    static boolean isXiaomi() {
        return "Xiaomi".equalsIgnoreCase(Build.MANUFACTURER)
                || "Redmi".equalsIgnoreCase(Build.BRAND) || "POCO".equalsIgnoreCase(Build.BRAND);
    }

    static String recoveryLabel(Activity activity) {
        if (activity.getSystemService(ActivityManager.class).isBackgroundRestricted())
            return "Android restricts background activity. Allow it in App settings.";
        if (!RecoveryJob.canRestart(activity))
            return "For a backup restart check, open Battery optimization → All apps → Trigger CTS → Don’t optimize. This can increase battery use.";
        return "Android can check for a stopped service about every 15 minutes. Checks may be delayed. Tap the Circle Search tile to retry immediately.";
    }

    static String lastExitLabel(Activity activity) {
        if (Build.VERSION.SDK_INT < 30) return null;
        ApplicationExitInfo exit = RecoveryJob.lastExit(activity);
        if (exit == null) return null;
        String reason;
        switch (exit.getReason()) {
            case ApplicationExitInfo.REASON_LOW_MEMORY: reason = "Low memory"; break;
            case ApplicationExitInfo.REASON_ANR: reason = "App stopped responding"; break;
            case ApplicationExitInfo.REASON_CRASH:
            case ApplicationExitInfo.REASON_CRASH_NATIVE: reason = "App crashed"; break;
            case ApplicationExitInfo.REASON_USER_REQUESTED: reason = "Stop requested"; break;
            case ApplicationExitInfo.REASON_USER_STOPPED: reason = "User profile stopped"; break;
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE: reason = "High resource use"; break;
            case ApplicationExitInfo.REASON_PERMISSION_CHANGE: reason = "Permissions changed"; break;
            case ApplicationExitInfo.REASON_PACKAGE_UPDATED: reason = "App updated"; break;
            case ApplicationExitInfo.REASON_SIGNALED: reason = "Signal " + exit.getStatus(); break;
            default: reason = "Other or unknown";
        }
        String time = DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT)
                .format(new Date(exit.getTimestamp()));
        return "Last process exit · " + time + " · " + reason;
    }

    static void autostart(Activity activity) {
        // This screen varies across HyperOS versions and regions.
        open(activity,new Intent().setClassName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                "Check Settings → Apps → Permissions → Background autostart.");
    }

    static void battery(Activity activity) {
        open(activity,new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                "Search Android settings for Battery optimization.");
    }

    static void notifications(Activity activity) {
        if (Build.VERSION.SDK_INT >= 33 && !activity.getPreferences(Activity.MODE_PRIVATE)
                .getBoolean("askedForNotification",false)) {
            activity.getPreferences(Activity.MODE_PRIVATE).edit().putBoolean("askedForNotification",true).apply();
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);
            return;
        }
        open(activity,new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName()),
                "Allow notifications in App settings.");
    }

    private static void open(Activity activity,Intent intent,String fallback) {
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity,fallback,Toast.LENGTH_LONG).show();
        }
    }
}
