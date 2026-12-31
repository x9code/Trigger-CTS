package dev.circle.trigger;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.*;

public final class SearchTile extends TileService {
    static final String ADDED = "tileAdded";

    @Override public void onTileAdded() {
        markAdded();
    }

    private void markAdded() {
        Shortcuts.prefs(this).edit().putBoolean(ADDED,true).apply();
    }

    @Override public void onTileRemoved() {
        Shortcuts.prefs(this).edit().putBoolean(ADDED,false).apply();
    }

    @Override public void onStartListening() {
        Tile tile = getQsTile();
        if (tile != null) {
            // Tiles already installed before this update won't get onTileAdded again.
            if (!Shortcuts.prefs(this).contains(ADDED)) markAdded();
            tile.setState(Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }

    @Override public void onClick() {
        if (!Shortcuts.prefs(this).getBoolean(ADDED,false)) markAdded();
        if (isLocked()) unlockAndRun(this::launch);
        else launch();
    }

    private void launch() {
        VolumeService service = VolumeService.connected;
        if (service != null && service.dismissTile()) return;
        Intent intent = new Intent(this, TileActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
        else launchLegacy(intent);
    }

    // Only Android 14+ provides the PendingIntent overload.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    private void launchLegacy(Intent intent) {
        startActivityAndCollapse(intent);
    }
}
