package dev.circle.trigger;

import android.accessibilityservice.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import static android.view.KeyEvent.*;

public final class VolumeService extends AccessibilityService {
    static VolumeService connected;
    static Runnable statusListener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private final SearchSession session = new SearchSession();
    private final Runnable expire = () -> {
        if (session.tracking()) stopWatching();
    };
    private boolean down, waiting, heldDown, doubled;

    static boolean enabled(Context context) {
        if (connected != null) return true;
        // A sticky restart may arrive before Android rebinds the accessibility service.
        ComponentName volume = new ComponentName(context,VolumeService.class);
        AccessibilityManager manager = context.getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info : manager.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (volume.equals(ComponentName.unflattenFromString(info.getId()))) return true;
        }
        return false;
    }

    @Override protected void onServiceConnected() {
        connected = this;
        audio = getSystemService(AudioManager.class);
        configure();
        // Android can rebind Accessibility after process death without opening the UI.
        ShortcutService.restore(this);
        if (statusListener != null) statusListener.run();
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
        main.removeCallbacks(lower);
        waiting = down = false;
    }

    void watch(String source) {
        session.start(source,SystemClock.uptimeMillis());
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) { session.reset(); return; }
        info.packageNames = null;
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        setServiceInfo(info);
        main.removeCallbacks(expire);
        main.postDelayed(expire,4500);
    }

    void stopWatching() {
        main.removeCallbacks(expire);
        session.reset();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        info.packageNames = new String[]{getPackageName()};
        info.eventTypes = AccessibilityEvent.TYPE_VIEW_CLICKED;
        setServiceInfo(info);
    }

    boolean closeIfOpen(String source) {
        if (!session.canClose(source) || !Shortcuts.unlocked(this)) return false;
        stopWatching();
        return performGlobalAction(GLOBAL_ACTION_BACK);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!session.tracking() || event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        session.window(String.valueOf(event.getPackageName()),String.valueOf(event.getClassName()),event.getEventTime());
        if (!session.tracking()) stopWatching();
        else if (session.visible()) {
            main.removeCallbacks(expire);
            // Stop monitoring if Android never reports a change away from the overlay.
            main.postDelayed(expire,180000);
        }
    }

    boolean dismissTile() {
        if (!session.matches("Quick Settings") || Build.VERSION.SDK_INT < 31) return false;
        performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
        main.postDelayed(() -> {
            if (session.canClose("Quick Settings")) Shortcuts.fromService(this,"Quick Settings");
        },450);
        return true;
    }
    @Override public void onInterrupt() { reset(); stopWatching(); }
    @Override public void onDestroy() {
        if (connected == this) {
            connected = null;
            if (statusListener != null) statusListener.run();
            SharedPreferences prefs = Shortcuts.prefs(this);
            if (!ShortcutService.keepActive(prefs) && !ShortcutService.motionEnabled(prefs))
                stopService(new Intent(this,ShortcutService.class));
        }
        main.removeCallbacksAndMessages(null);
        reset();
        super.onDestroy();
    }
}
