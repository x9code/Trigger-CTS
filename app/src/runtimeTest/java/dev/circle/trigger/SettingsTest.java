package dev.circle.trigger;

import android.app.AlertDialog;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.SeekBar;
import android.widget.RadioButton;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=37)
public class SettingsTest {
    private Application app;
    private SharedPreferences prefs;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        prefs = Shortcuts.prefs(app);
        prefs.edit().clear().commit();
        shadowOf(app.getPackageManager()).setSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER,true);
    }

    private static View find(View view,String name) {
        if (view.getVisibility()!=View.VISIBLE) return null;
        if (name.equals(view.getContentDescription()) ||
                (view instanceof TextView && name.equals(((TextView)view).getText().toString()))) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i=0;i<group.getChildCount();i++) {
                View result = find(group.getChildAt(i),name);
                if (result!=null) return result;
            }
        }
        return null;
    }

    private void touch(SeekBar slider,int action,int percent) {
        int track = slider.getWidth() - slider.getPaddingLeft() - slider.getPaddingRight();
        assertTrue(track > 0);
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now,now,action,
                slider.getPaddingLeft()+track*percent/100f,slider.getHeight()/2f,0);
        try { assertTrue(slider.onTouchEvent(event)); }
        finally { event.recycle(); }
    }

    @Test @Config(sdk={28,34,37}) public void sliderTicksArePacedAndBothEndsGiveFeedback() {
        prefs.edit().putBoolean("back",true).putBoolean("shake",true).commit();
        int tick = Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_TICK
                : HapticFeedbackConstants.CLOCK_TICK;
        int fine = Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                : HapticFeedbackConstants.CLOCK_TICK;
        int end = Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.VIRTUAL_KEY;
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            for (String name : new String[]{"Back tap sensitivity","Shake sensitivity"}) {
                SeekBar bar = (SeekBar)find(controller.get().page,name);
                int before = shadowOf(bar).lastHapticFeedbackPerformed();
                bar.setProgress(40);
                assertEquals(before,shadowOf(bar).lastHapticFeedbackPerformed());
                touch(bar,MotionEvent.ACTION_DOWN,40);
                touch(bar,MotionEvent.ACTION_MOVE,60);
                assertEquals(tick,shadowOf(bar).lastHapticFeedbackPerformed());
                touch(bar,MotionEvent.ACTION_MOVE,61);
                assertEquals(tick,shadowOf(bar).lastHapticFeedbackPerformed());
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50));
                touch(bar,MotionEvent.ACTION_MOVE,62);
                assertEquals(fine,shadowOf(bar).lastHapticFeedbackPerformed());
                touch(bar,MotionEvent.ACTION_MOVE,100);
                assertEquals(end,shadowOf(bar).lastHapticFeedbackPerformed());
                touch(bar,MotionEvent.ACTION_UP,100);

                // A fresh drag can tick immediately, even right after an end stop.
                touch(bar,MotionEvent.ACTION_DOWN,100);
                touch(bar,MotionEvent.ACTION_MOVE,75);
                assertEquals(tick,shadowOf(bar).lastHapticFeedbackPerformed());
                touch(bar,MotionEvent.ACTION_UP,0);
                assertEquals(end,shadowOf(bar).lastHapticFeedbackPerformed());
            }
        }
    }

    @Test public void disabledSliderHapticsDoNotAffectSaving() {
        prefs.edit().putBoolean("back",true).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            SeekBar bar = (SeekBar)find(controller.get().page,"Back tap sensitivity");
            bar.setHapticFeedbackEnabled(false);
            int before = shadowOf(bar).lastHapticFeedbackPerformed();
            touch(bar,MotionEvent.ACTION_DOWN,0);
            touch(bar,MotionEvent.ACTION_MOVE,55);
            touch(bar,MotionEvent.ACTION_UP,100);
            assertEquals(before,shadowOf(bar).lastHapticFeedbackPerformed());
            assertEquals(100,MotionShortcut.TAP.percent(prefs));
        }
    }

    @Test public void gestureChangesSurviveRecreationAndKeepIndependentLevels() {
        prefs.edit().putBoolean("shake",true).putInt("shakeThreshold",Motion.SHAKE_HIGH).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            View page = controller.get().page;
            assertNull(find(page,"Back tap sensitivity"));
            assertEquals(100,((SeekBar)find(page,"Shake sensitivity")).getProgress());
            find(page,"Back tap, Tap the back twice").performClick();
            assertTrue(prefs.getBoolean("back",false));
            shadowOf(Looper.getMainLooper()).idle();
            SeekBar tap = (SeekBar)find(page,"Back tap sensitivity");
            assertEquals(0,tap.getProgress());
            touch(tap,MotionEvent.ACTION_DOWN,5);
            touch(tap,MotionEvent.ACTION_MOVE,37);
            assertNotNull(find(page,"37%"));
            assertEquals(0,MotionShortcut.TAP.percent(prefs));
            prefs.edit().putString("last","Test").apply();
            assertEquals(37,tap.getProgress());
            touch(tap,MotionEvent.ACTION_UP,37);
            assertEquals(37,MotionShortcut.TAP.percent(prefs));
            assertEquals(100,MotionShortcut.SHAKE.percent(prefs));
            controller.recreate();
            page = controller.get().page;
            assertEquals(37,((SeekBar)find(page,"Back tap sensitivity")).getProgress());
            assertNotNull(find(page,"2 enabled"));
            find(page,"Back tap, Tap the back twice").performClick();
            assertNull(find(page,"Back tap sensitivity"));
            find(page,"Back tap, Tap the back twice").performClick();
            assertEquals(37,((SeekBar)find(page,"Back tap sensitivity")).getProgress());
        }
    }

    @Test public void legacyPresetsAndKeyboardControl() {
        prefs.edit().putBoolean("back",true).putBoolean("shake",true)
                .putInt("tapThreshold",Motion.TAP_MEDIUM).putInt("shakeThreshold",Motion.SHAKE_LOW).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            View page=controller.get().page;
            SeekBar tap = (SeekBar)find(page,"Back tap sensitivity");
            SeekBar shake = (SeekBar)find(page,"Shake sensitivity");
            assertEquals(50,tap.getProgress());
            assertEquals(0,shake.getProgress());
            assertTrue(shake.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT)));
            assertEquals(1,MotionShortcut.SHAKE.percent(prefs));
            assertEquals(50,MotionShortcut.TAP.percent(prefs));
        }
    }

    @Test public void noMotionSensorHidesBothSliders() {
        shadowOf(app.getPackageManager()).setSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER,false);
        prefs.edit().putBoolean("back",true).putBoolean("shake",true).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            View page=controller.get().page;
            assertNull(find(page,"Back tap sensitivity"));
            assertNull(find(page,"Shake sensitivity"));
            assertNotNull(find(page,"No motion sensor"));
        }
    }

    @Test public void actionsAreIndependentAndRemembered() {
        prefs.edit().putBoolean("back",true).putBoolean("shake",true).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            View page = controller.get().page;
            assertTrue(((RadioButton)find(page,"Back tap action, Search")).isChecked());
            find(page,"Shake action, Screenshot").performClick();
            assertTrue(MotionShortcut.SHAKE.screenshot(prefs));
            assertFalse(MotionShortcut.TAP.screenshot(prefs));
            assertNotNull(find(page,"Set up screenshots"));
            assertNotNull(find(page,"1 enabled"));
            ShadowAlertDialog.getLatestAlertDialog().dismiss();
            controller.recreate();
            page = controller.get().page;
            assertTrue(((RadioButton)find(page,"Shake action, Screenshot")).isChecked());
            find(page,"Shake action, Search").performClick();
            assertNull(find(page,"Set up screenshots"));
            assertFalse(MotionShortcut.SHAKE.screenshot(prefs));
            assertNotNull(find(page,"2 enabled"));
        }
    }

    @Test public void missingAccessNeverOpensSearchInPlaceOfScreenshot() {
        prefs.edit().putBoolean("backScreenshot",true).commit();
        shadowOf(app.getSystemService(android.app.KeyguardManager.class)).setKeyguardLocked(false);
        Shortcuts.fromMotion(app,MotionShortcut.TAP);
        assertTrue(prefs.getString("last","").contains("Enable Accessibility"));
    }

    @Test public void setupNeedsUserConsentAndKeepsSavedPreference() {
        prefs.edit().putBoolean("down",true).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity home = controller.get();
            assertNotNull(find(home.page,"Accessibility is off"));
            find(home.page,"Set up").performClick();
            assertNull(shadowOf(home).getNextStartedActivity());
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS,shadowOf(home).getNextStartedActivity().getAction());
            assertTrue(prefs.getBoolean("down",false));
        }
    }

    @Test public void closingCanBeSetUpWithoutEnablingTheVolumeShortcut() {
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity home=controller.get();
            assertNotNull(find(home.page,"Set up Accessibility"));
            ((View)find(home.page,"Close with a shortcut").getParent().getParent()).performClick();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS,shadowOf(home).getNextStartedActivity().getAction());
            assertFalse(prefs.getBoolean("down",false));
        }
    }

    @Test public void tileCallbacksRefreshHome() {
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            SearchTile tile = Robolectric.setupService(SearchTile.class);
            View page = controller.get().page;
            assertNotNull(find(page,"Add tile"));
            tile.onTileAdded();
            assertNull(find(page,"Add tile"));
            assertNotNull(find(page,"1 enabled"));
            tile.onTileRemoved();
            assertNotNull(find(page,"Add tile"));
            assertNotNull(find(page,"None enabled"));
        }
    }

    @Test public void keepActiveAndSettingsLink() {
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity home = controller.get();
            ((View)find(home.page,"Keep active").getParent()).performClick();
            assertFalse(ShortcutService.keepActive(prefs));
            ((View)find(home.page,"Background settings").getParent().getParent()).performClick();
            Intent intent = shadowOf(home).getNextStartedActivity();
            assertEquals(new ComponentName(app,BackgroundActivity.class),intent.getComponent());
        }
    }

    @Test public void notificationChannelCanBeBlockedIndependently() {
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        shadowOf(manager).setNotificationsEnabled(true);
        manager.createNotificationChannel(new NotificationChannel(ShortcutService.CHANNEL,
                "Active controls",NotificationManager.IMPORTANCE_NONE));
        try (ActivityController<BackgroundActivity> controller=Robolectric.buildActivity(BackgroundActivity.class).setup()) {
            BackgroundActivity settings = controller.get();
            assertFalse(BackgroundSettings.notificationsEnabled(settings));
            BackgroundSettings.notifications(settings);
            Intent intent = shadowOf(settings).getNextStartedActivity();
            assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS,intent.getAction());
            assertEquals(ShortcutService.CHANNEL,intent.getStringExtra(Settings.EXTRA_CHANNEL_ID));
        }
    }

    @Config(sdk={28,34,35,37})
    @Test public void upgradeWithSavedPreferences() {
        prefs.edit().putBoolean("back",true).putBoolean("down",true)
                .putBoolean("keepActive",false).putInt("tapThreshold",8).commit();
        boolean preview = "preview".equals(BuildConfig.BUILD_TYPE);
        assertEquals(preview ? "dev.circle.trigger.preview" : "dev.circle.trigger",app.getPackageName());
        assertEquals(preview ? "Trigger CTS Preview" : "Trigger CTS",app.getString(R.string.app_name));
        assertEquals(preview ? "CTS Preview" : "Circle Search",app.getString(R.string.tile_name));
        try (ActivityController<MainActivity> main = Robolectric.buildActivity(MainActivity.class).setup();
             ActivityController<BackgroundActivity> settings = Robolectric.buildActivity(BackgroundActivity.class).setup()) {
            assertNotNull(main.get().getWindow());
            assertNotNull(settings.get().getWindow());
        }
        assertTrue(prefs.getBoolean("back",false));
        assertTrue(prefs.getBoolean("down",false));
        assertFalse(prefs.getBoolean("keepActive",true));
        assertEquals(8,prefs.getInt("tapThreshold",0));
    }
}
