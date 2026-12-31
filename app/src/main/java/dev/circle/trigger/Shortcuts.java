package dev.circle.trigger;

import android.accessibilityservice.AccessibilityService;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.AudioAttributes;
import android.provider.Settings;
import android.widget.Toast;

final class Shortcuts {
    static final String TILE = "Quick Settings";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("shortcuts", Context.MODE_PRIVATE);
    }

    static boolean unlocked(Context c) {
        return c.getSystemService(PowerManager.class).isInteractive()
                && !c.getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    static String fire(Context c, String source) {
        VolumeService service = VolumeService.connected;
        if (service != null && service.handleRepeat(source)) return null;
        if (service != null) service.watch(SystemClock.uptimeMillis());
        String error = Trigger.run(c);
        if (error != null && service != null) service.stopWatching();
        record(c,source,"Request sent",error);
        return error;
    }

    static void record(Context c,String source,String action,String error) {
        if (error == null) click(c);
        prefs(c).edit().putString("last",source+" · "+(error == null ? action : error))
                .putLong("time",System.currentTimeMillis()).apply();
    }

    @SuppressWarnings("deprecation")
    private static void click(Context c) {
        try {
            Vibrator motor = c.getSystemService(Vibrator.class);
            if (motor == null || !motor.hasVibrator()) return;
            VibrationEffect effect = Build.VERSION.SDK_INT >= 29
                    ? VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                    : VibrationEffect.createOneShot(18,VibrationEffect.DEFAULT_AMPLITUDE);
            if (Build.VERSION.SDK_INT >= 33) {
                motor.vibrate(effect,new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH).build());
            } else if (Settings.System.getInt(c.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED,1) != 0) {
                motor.vibrate(effect,new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build());
            }
        } catch (RuntimeException ignored) {
            // A device without working haptics should still launch search.
        }
    }

    static void fromMotion(Context c,MotionShortcut gesture) {
        if (!unlocked(c)) return;
        if (!gesture.screenshot(prefs(c))) {
            fromService(c,gesture.title);
            return;
        }
        // Let Android handle capture, storage and protected screens. Never fall
        // through to search or Back when a screenshot was requested.
        VolumeService service = VolumeService.connected;
        String error = null;
        if (service == null) {
            error = "Enable Accessibility in "+c.getString(R.string.app_name)+" for screenshots.";
        } else {
            try {
                if (!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT))
                    error = "Screenshot unavailable on this screen.";
            } catch (SecurityException denied) {
                error = "Android blocked the screenshot.";
            }
        }
        record(c,gesture.title,"Screenshot requested",error);
        if (error != null) Toast.makeText(c,error,Toast.LENGTH_SHORT).show();
    }

    static void fromService(Context c,String name) {
        if (!unlocked(c)) return;
        String error = fire(c,name);
        if (error != null) Toast.makeText(c,error,Toast.LENGTH_SHORT).show();
    }
}
