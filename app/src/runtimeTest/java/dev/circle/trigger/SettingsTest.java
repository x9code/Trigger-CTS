package dev.circle.trigger;

import android.app.AlertDialog;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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

    @Test public void gestureChangesSurviveRecreationAndKeepIndependentLevels() {
        prefs.edit().putBoolean("shake",true).putInt("shakeThreshold",Motion.SHAKE_HIGH).commit();
        try (ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            View page = controller.get().page;
            assertNotNull(find(page,"High sensitivity"));
            find(page,"Back tap, Tap the back twice").performClick();
            assertTrue(prefs.getBoolean("back",false));
            find(page,"Back tap, change sensitivity, Low").performClick();
            AlertDialog choice = ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(choice.getListView().isItemChecked(0));
            choice.getListView().performItemClick(null,1,1);
            assertEquals(Motion.TAP_MEDIUM,prefs.getInt("tapThreshold",0));
            assertEquals(Motion.SHAKE_HIGH,prefs.getInt("shakeThreshold",0));
            controller.recreate();
            assertNotNull(find(controller.get().page,"Medium sensitivity"));
            assertNotNull(find(controller.get().page,"2 enabled"));
        }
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
            assertEquals(app.getPackageName(),home.getString(R.string.access_package));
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
        assertEquals(app.getPackageName(),app.getString(R.string.access_package));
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
