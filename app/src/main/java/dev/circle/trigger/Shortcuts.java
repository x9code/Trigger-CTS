package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.os.*;
import android.media.AudioAttributes;
import android.provider.Settings;
import android.widget.Toast;

final class Shortcuts {
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("shortcuts", Context.MODE_PRIVATE);
    }

    static boolean unlocked(Context c) {
        return c.getSystemService(PowerManager.class).isInteractive()
                && !c.getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    static String fire(Context c, String source) {
        VolumeService service = VolumeService.connected;
        boolean closing = service != null && service.closeIfOpen(source);
        if (!closing && service != null) service.watch(source);
        String error = closing ? null : Trigger.run(c);
        if (error != null && service != null) service.stopWatching();
        if (error == null) click(c);
        prefs(c).edit().putString("last",source + (closing ? " · Dismiss requested" : error == null ? " · Request sent" : " · " + error))
                .putLong("time",System.currentTimeMillis()).apply();
        return error;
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

    static void fromService(Context c,String name) {
        if (!unlocked(c)) return;
        String error = fire(c,name);
        if (error != null) Toast.makeText(c,error,Toast.LENGTH_SHORT).show();
    }
}
