package dev.circle.trigger;

import android.accessibilityservice.*;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.*;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import static android.view.KeyEvent.*;

public final class VolumeService extends AccessibilityService {
    static VolumeService connected;
    private final Handler main = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private boolean down, waiting, heldDown, doubled;

    @Override protected void onServiceConnected() {
        connected = this;
        audio = getSystemService(AudioManager.class);
        configure();
    }

    void configure() {
        reset();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        SharedPreferences prefs = Shortcuts.prefs(this);
        if (prefs.getBoolean("down",false))
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        else info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        setServiceInfo(info);
    }

    private void adjust(int direction) {
        if (Shortcuts.unlocked(this) && audio.getMode() == AudioManager.MODE_NORMAL) {
            try {
                audio.adjustSuggestedStreamVolume(direction,AudioManager.USE_DEFAULT_STREAM_TYPE,
                        AudioManager.FLAG_SHOW_UI);
            } catch (SecurityException blocked) {
                // Android can refuse changes that cross the Do Not Disturb boundary.
            }
        }
    }

    private final Runnable lower = () -> {
        waiting = false;
        adjust(AudioManager.ADJUST_LOWER);
    };

    @Override protected boolean onKeyEvent(KeyEvent e) {
        int key = e.getKeyCode();
        if (key != KEYCODE_VOLUME_DOWN) return false;
        if (!Shortcuts.unlocked(this) || audio.getMode() != AudioManager.MODE_NORMAL) {
            reset();
            return false;
        }
        boolean press = e.getAction() == ACTION_DOWN;
        SharedPreferences prefs = Shortcuts.prefs(this);
        if (!prefs.getBoolean("down",false)) return false;
        if (press && e.getRepeatCount() == 0) {
            down = true;
            heldDown = false;
            doubled = waiting;
            if (waiting) {
                main.removeCallbacks(lower);
                waiting = false;
                Shortcuts.fromService(this,"Double Volume Down");
            }
        } else if (!down) return false;
        else if (press) {
            heldDown = true;
            if (!doubled) adjust(AudioManager.ADJUST_LOWER);
        } else {
            down = false;
            if (!heldDown && !doubled && !e.isCanceled()) {
                waiting = true;
                main.postDelayed(lower,350);
            }
        }
        return true;
    }

    private void reset() {
        main.removeCallbacksAndMessages(null);
        waiting = down = false;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent ignored) {}
    @Override public void onInterrupt() { reset(); }
    @Override public void onDestroy() {
        connected = null;
        reset();
        super.onDestroy();
    }
}
