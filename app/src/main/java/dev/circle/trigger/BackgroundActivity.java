package dev.circle.trigger;

import android.app.ActivityManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class BackgroundActivity extends SettingsPage {
    private Setting battery,alerts;
    private TextView guidance;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout bar = row(page,0);
        bar.addView(iconButton(R.drawable.back,"Back",v -> finish()),dp(48),dp(48));
        TextView title = text("Background settings",21,ink,true);
        title.setAccessibilityHeading(true);
        title.setPadding(dp(12),0,0,0);
        bar.addView(title,flex());
        note("Shortcuts start after the first unlock following a restart. If they stop, tap the "
                +getString(R.string.tile_name)+" tile to retry.");
        section("Phone settings");
        boolean xiaomi = BackgroundSettings.isXiaomi();
        String app = getString(R.string.app_name);
        if (xiaomi) {
            setting("Background autostart","Allow "+app+" to start automatically.",
                    R.drawable.refresh,tint,accent).link(v -> BackgroundSettings.autostart(this));
        }
        setting("App settings",xiaomi ? "Choose Battery saver → No restrictions." :
                "Allow the app to run in the background.",R.drawable.sliders,tint,accent)
                .link(v -> BackgroundSettings.open(this,new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package",getPackageName(),null)),"Find "+app+" under Settings → Apps."));
        if (Build.VERSION.SDK_INT >= 31) {
            battery = setting("Battery optimization","",R.drawable.battery,tint,accent);
            battery.link(v -> BackgroundSettings.battery(this));
        }
        alerts = setting("Service notification","",R.drawable.bell,tint,accent);
        alerts.link(v -> BackgroundSettings.notifications(this));
        heading("Automatic recovery");
        guidance = note("");
        String exit = BackgroundSettings.lastExitLabel(this);
        if (exit!=null) note(exit);
        note("To stop the service, turn off Keep active, Volume Down, Back tap and Shake.");
    }

    @Override protected void onResume() {
        super.onResume();
        boolean restricted = getSystemService(ActivityManager.class).isBackgroundRestricted();
        if (battery!=null) {
            boolean exempt = getSystemService(android.os.PowerManager.class)
                    .isIgnoringBatteryOptimizations(getPackageName());
            battery.detail.setText(exempt ? "Optimization is off." :
                    "Choose All apps → "+getString(R.string.app_name)+" → Don’t optimize.");
        }
        boolean shown = BackgroundSettings.notificationsEnabled(this);
        alerts.detail.setText(shown ? "On · Shows the timer while the service runs." : "Off · Tap to show the service timer.");
        if (ShortcutService.keepActive(prefs)) RecoveryJob.schedule(this);
        String message;
        if (!ShortcutService.keepActive(prefs)) message = "Turn on Keep active to allow backup restart checks.";
        else if (restricted) message = "Android restricts background activity. Allow it in App settings.";
        else if (!RecoveryJob.canRestart(this)) message = "Turn off battery optimization to allow backup restart checks. This may increase battery use.";
        else message = "Android can check for a stopped service every 15 minutes. Your phone may delay these checks.";
        guidance.setText(message);
    }
}
