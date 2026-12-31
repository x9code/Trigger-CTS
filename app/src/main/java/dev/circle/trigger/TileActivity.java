package dev.circle.trigger;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

public final class TileActivity extends Activity {
    private static final Handler launch = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Restore shortcuts during the user-initiated tile launch.
        ShortcutService.restore(this);
        if (VolumeService.connected != null) VolumeService.connected.configure();

        // Finish before a window can affect the status bar. Only keep the application
        // context while Control Centre collapses, and ignore stale or repeated taps.
        Context app = getApplicationContext();
        long tapped = SystemClock.elapsedRealtime();
        launch.removeCallbacksAndMessages(null);
        launch.postDelayed(() -> {
            if (SystemClock.elapsedRealtime() - tapped < 2000)
                Shortcuts.fromService(app,"Quick Settings");
        },450);
        finish();
    }
}
