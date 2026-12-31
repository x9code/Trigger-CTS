package dev.circle.trigger;

import android.app.Application;
import android.app.KeyguardManager;
import android.os.Looper;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import java.time.Duration;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=37)
public class TileLaunchTest {
    private Application app;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        shadowOf(app.getSystemService(KeyguardManager.class)).setKeyguardLocked(false);
        Shortcuts.prefs(app).edit().clear().putBoolean("keepActive",false).commit();
    }

    private void tap() {
        ActivityController<TileActivity> controller = Robolectric.buildActivity(TileActivity.class).create();
        TileActivity activity = controller.get();
        assertTrue(activity.isFinishing());
        assertFalse(activity.getWindow().getDecorView().isAttachedToWindow());
        android.util.TypedValue themeFlag = new android.util.TypedValue();
        assertTrue(activity.getTheme().resolveAttribute(android.R.attr.windowNoDisplay,themeFlag,true));
        assertTrue(themeFlag.data != 0);
        controller.destroy();
    }

    private void advance(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private String last() { return Shortcuts.prefs(app).getString("last",""); }

    @Test public void requestAfterShadeCollapsesEvenWithNoService() {
        tap();
        assertNull(shadowOf(app).getNextStartedService());
        advance(400);
        assertEquals("",last());
        advance(100);
        assertTrue(last().startsWith("Quick Settings"));
        Shortcuts.prefs(app).edit().remove("last").commit();
        advance(2000);
        assertEquals("",last());
    }

    @Test public void twoTapsCoalesce() {
        tap();
        advance(200);
        tap();
        advance(300);
        assertEquals("",last());
        advance(200);
        assertTrue(last().startsWith("Quick Settings"));
    }

    @Test public void lockBeforeRequestCancelsIt() {
        tap();
        shadowOf(app.getSystemService(KeyguardManager.class)).setKeyguardLocked(true);
        advance(500);
        assertEquals("",last());
    }
}
