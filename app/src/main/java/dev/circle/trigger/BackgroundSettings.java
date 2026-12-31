package dev.circle.trigger;

import android.Manifest;
import android.app.Activity;
import android.app.ApplicationExitInfo;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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

    static boolean notificationsEnabled(Activity activity) {
        NotificationManager manager = activity.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(ShortcutService.CHANNEL);
        return manager.areNotificationsEnabled() &&
                (channel == null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }

    static void notifications(Activity activity) {
        NotificationManager manager = activity.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 33 && !manager.areNotificationsEnabled()
                && !activity.getPreferences(Activity.MODE_PRIVATE)
                .getBoolean("askedForNotification",false)) {
            activity.getPreferences(Activity.MODE_PRIVATE).edit().putBoolean("askedForNotification",true).apply();
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);
            return;
        }
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName());
        if (manager.areNotificationsEnabled() && manager.getNotificationChannel(ShortcutService.CHANNEL)!=null) {
            intent.setAction(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_CHANNEL_ID,ShortcutService.CHANNEL);
        }
        open(activity,intent,"Allow notifications in App settings.");
    }

    static void open(Activity activity,Intent intent,String fallback) {
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity,fallback,Toast.LENGTH_LONG).show();
        }
    }
}
