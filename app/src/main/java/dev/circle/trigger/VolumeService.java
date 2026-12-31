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
    private String pendingClose;
    private final Runnable cancelClose = () -> pendingClose = null;
    private final Runnable afterShade = () -> {
        if (session.visible()) handleRepeat(Shortcuts.TILE);
    };
    private boolean down, waiting, heldDown, doubled;
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            reset();
            if (session.tracking()) stopWatching();
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        registerReceiver(screenOff,new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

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
        if (!session.tracking()) idleEvents(info);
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

    // Recent Android versions can replace the package filter when a search opens.
    // Older versions can accumulate filters, so only watch app-initiated searches there.
    private static void idleEvents(AccessibilityServiceInfo info) {
        boolean googleOnly = Build.VERSION.SDK_INT >= 34;
        info.packageNames = googleOnly ? new String[]{SearchSession.GOOGLE} : null;
        info.eventTypes = googleOnly ? AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED : 0;
    }

    void watch(long requested) {
        session.start(requested);
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) { session.reset(); return; }
        info.packageNames = null;
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        setServiceInfo(info);
        main.removeCallbacks(expire);
        main.postDelayed(expire,SearchSession.OPEN_TIMEOUT_MS);
    }

    void stopWatching() {
        main.removeCallbacks(expire);
        main.removeCallbacks(afterShade);
        main.removeCallbacks(cancelClose);
        pendingClose = null;
        session.reset();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        idleEvents(info);
        setServiceInfo(info);
    }

    // Every shortcut toggles the same overlay, including during the opening animation.
    boolean handleRepeat(String source) {
        if (!session.tracking()) return false;
        if (!Shortcuts.unlocked(this)) {
            stopWatching();
            return true;
        }
        pendingClose = source;
        main.removeCallbacks(cancelClose);
        main.postDelayed(cancelClose,2000);
        closeWhenReady();
        return true;
    }

    private void closeWhenReady() {
        if (pendingClose == null || !session.canClose()) return;
        String source = pendingClose;
        stopWatching();
        if (!Shortcuts.unlocked(this)) return;
        // Never fall through to a new launch if Android declines Back.
        boolean closed = performGlobalAction(GLOBAL_ACTION_BACK);
        Shortcuts.record(this,source,"Dismiss requested",closed ? null : "Unable to close search");
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String pkg = String.valueOf(event.getPackageName());
        String name = String.valueOf(event.getClassName());
        long when = event.getEventTime();
        if (!session.tracking()) {
            // Also recognize Circle to Search opened by the system's long press.
            if (Build.VERSION.SDK_INT < 34 || !SearchSession.isSearch(pkg,name)
                    || SystemClock.uptimeMillis()-when > 1000 || !Shortcuts.unlocked(this)) return;
            watch(when);
        }
        session.window(pkg,name,event.getWindowId(),when);
        if (!session.tracking()) stopWatching();
        else if (session.visible()) {
            main.removeCallbacks(expire);
            // Stop monitoring if Android never reports a change away from the overlay.
            main.postDelayed(expire,180000);
            closeWhenReady();
        }
    }

    boolean dismissTile() {
        if (!session.visible()) return false;
        session.covered();
        if (Build.VERSION.SDK_INT < 31) return false;
        if (!performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)) return false;
        // Give Control Centre time to collapse. If it still covers search,
        // handleRepeat waits for the window event instead of relaunching.
        main.removeCallbacks(afterShade);
        main.postDelayed(afterShade,450);
        return true;
    }
    @Override public void onInterrupt() { reset(); stopWatching(); }
    @Override public void onDestroy() {
        unregisterReceiver(screenOff);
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
