package dev.circle.trigger;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAccessibilityService;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static android.accessibilityservice.AccessibilityService.*;
import static android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=37,shadows=SearchToggleTest.ConnectedService.class)
public class SearchToggleTest {
    private static final String LENS="com.google.android.apps.search.lens.LensientActivity";
    private ServiceController<VolumeService> controller;
    private VolumeService service;

    @Implements(AccessibilityService.class)
    public static class ConnectedService extends ShadowAccessibilityService {
        private AccessibilityServiceInfo info = new AccessibilityServiceInfo();
        @Implementation protected AccessibilityServiceInfo getServiceInfo() { return info; }
        @Implementation protected void setServiceInfo(AccessibilityServiceInfo info) { this.info=info; }
    }

    @Before public void setup() {
        controller=Robolectric.buildService(VolumeService.class).create();
        service=controller.get();
        shadowOf(service.getSystemService(KeyguardManager.class)).setKeyguardLocked(false);
        Shortcuts.prefs(service).edit().clear().putBoolean("keepActive",false).commit();
        service.onServiceConnected();
    }

    @After public void destroy() { controller.destroy(); }

    private List<Integer> actions() { return shadowOf(service).getGlobalActionsPerformed(); }

    private void window(String pkg,String name) {
        AccessibilityEvent event=AccessibilityEvent.obtain(TYPE_WINDOW_STATE_CHANGED);
        event.setPackageName(pkg);
        event.setClassName(name);
        event.setEventTime(SystemClock.uptimeMillis());
        service.onAccessibilityEvent(event);
    }

    private void open() {
        service.watch(SystemClock.uptimeMillis());
        window(SearchSession.GOOGLE,LENS);
    }

    private void advance(int ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    @Test public void everyShortcutClosesActiveSearchAndNeverStartsAnotherRequest() {
        for (String source : new String[]{"Back tap","Shake","Double Volume Down",Shortcuts.TILE,"Test button"}) {
            open();
            int before = actions().size();
            assertNull(Shortcuts.fire(service,source));
            assertEquals(before+1,actions().size());
            assertEquals(Integer.valueOf(GLOBAL_ACTION_BACK),actions().get(before));
            assertEquals(source+" · Dismiss requested",Shortcuts.prefs(service).getString("last",""));
            assertFalse(service.handleRepeat(source));
        }
    }

    @Test public void recognizesSystemSearchButNotOtherGoogleScreens() {
        assertArrayEquals(new String[]{SearchSession.GOOGLE},service.getServiceInfo().packageNames);
        window(SearchSession.GOOGLE,"OtherActivity");
        assertFalse(service.handleRepeat("Shake"));
        window(SearchSession.GOOGLE,LENS);
        assertNull(service.getServiceInfo().packageNames);
        Shortcuts.fromService(service,"Shake");
        assertEquals(Collections.singletonList(GLOBAL_ACTION_BACK),actions());
        assertArrayEquals(new String[]{SearchSession.GOOGLE},service.getServiceInfo().packageNames);
    }

    @Test public void eitherGestureCanCaptureWithoutClosingSearch() {
        for (MotionShortcut capture : MotionShortcut.values()) {
            MotionShortcut search = capture == MotionShortcut.TAP ? MotionShortcut.SHAKE : MotionShortcut.TAP;
            Shortcuts.prefs(service).edit().putBoolean(capture.screenshotKey,true)
                    .putBoolean(search.screenshotKey,false).commit();
            open();
            int before = actions().size();
            Shortcuts.fromMotion(service,capture);
            assertEquals(Integer.valueOf(GLOBAL_ACTION_TAKE_SCREENSHOT),actions().get(before));
            Shortcuts.fromMotion(service,search);
            assertEquals(Integer.valueOf(GLOBAL_ACTION_BACK),actions().get(before+1));
            assertEquals(before+2,actions().size());
        }
    }

    @Test public void lockedScreenIgnoresScreenshotGesture() {
        Shortcuts.prefs(service).edit().putBoolean("shakeScreenshot",true).commit();
        shadowOf(service.getSystemService(KeyguardManager.class)).setKeyguardLocked(true);
        Shortcuts.fromMotion(service,MotionShortcut.SHAKE);
        assertTrue(actions().isEmpty());
    }

    @Test public void quickRepeatWaitsForConfirmation() {
        service.watch(SystemClock.uptimeMillis());
        Shortcuts.fromService(service,"Back tap");
        assertTrue(actions().isEmpty());
        window(SearchSession.GOOGLE,LENS);
        assertEquals(Collections.singletonList(GLOBAL_ACTION_BACK),actions());
    }

    @Test public void unconfirmedRequestExpiresWithoutSendingBack() {
        service.watch(SystemClock.uptimeMillis());
        assertTrue(service.handleRepeat("Shake"));
        window("another.app",LENS);
        advance(5000);
        assertTrue(actions().isEmpty());
        assertFalse(service.handleRepeat("Shake"));
    }

    @Test public void slowControlCentreWaitsForSearchToReturn() {
        open();
        window("com.android.systemui","Shade");
        assertTrue(service.dismissTile());
        advance(900);
        assertEquals(Collections.singletonList(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE),actions());
        window(SearchSession.GOOGLE,LENS);
        assertEquals(2,actions().size());
        assertEquals(Integer.valueOf(GLOBAL_ACTION_BACK),actions().get(1));
    }

    @Test public void appSwitchOrTimeoutCancelsDelayedClose() {
        open();
        assertTrue(service.dismissTile());
        advance(600);
        window("another.app","Activity");
        advance(400);
        assertFalse(service.handleRepeat("Shake"));
        open();
        assertTrue(service.dismissTile());
        advance(3000);
        window(SearchSession.GOOGLE,LENS);
        assertFalse(actions().contains(GLOBAL_ACTION_BACK));
    }

    @Test public void noBackAfterManualDismissalOrScreenLock() {
        open();
        window("another.app","Activity");
        assertFalse(service.handleRepeat("Shake"));
        open();
        service.sendBroadcast(new Intent(Intent.ACTION_SCREEN_OFF));
        advance(10);
        assertFalse(service.handleRepeat("Shake"));
        assertTrue(actions().isEmpty());
    }

    @Test @Config(sdk=28) public void legacyAndroidWatchesOnlyWhileSearching() {
        assertEquals(0,service.getServiceInfo().eventTypes);
        open();
        assertEquals(TYPE_WINDOW_STATE_CHANGED,service.getServiceInfo().eventTypes);
        assertTrue(service.handleRepeat("Back tap"));
        assertEquals(Collections.singletonList(GLOBAL_ACTION_BACK),actions());
        assertEquals(0,service.getServiceInfo().eventTypes);
    }
}
