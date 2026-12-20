package dev.circle.trigger;

import android.app.Activity;
import android.widget.Toast;

public final class TileActivity extends Activity {
    private final Runnable fire = () -> {
        String error = Shortcuts.fire(this,"Quick Settings");
        finish();
        if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show();
    };

    @Override protected void onResume() {
        super.onResume();
        // Let the shade clear so Google sees the underlying app.
        getWindow().getDecorView().postDelayed(fire, 400);
    }

    @Override protected void onPause() {
        getWindow().getDecorView().removeCallbacks(fire);
        super.onPause();
        if (!isFinishing()) finish();
    }
}
