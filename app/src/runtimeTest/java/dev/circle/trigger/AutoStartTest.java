package dev.circle.trigger;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.PowerManager;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=37)
public class AutoStartTest {
    Application app;
    JobScheduler jobs;
    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        jobs = app.getSystemService(JobScheduler.class);
        shadowOf(app.getSystemService(PowerManager.class)).setIgnoringBatteryOptimizations(app.getPackageName(),true);
    }
    @Test public void bootAndUpdateStartService() {
        StartupReceiver receiver = new StartupReceiver();
        for (String action : new String[]{Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED}) {
            receiver.onReceive(app,new Intent(action));
            Intent service = shadowOf(app).getNextStartedService();
            assertEquals(new ComponentName(app, ShortcutService.class),service.getComponent());
        }
        assertEquals(1,jobs.getAllPendingJobs().size());
        assertTrue(jobs.getAllPendingJobs().get(0).isPersisted());
    }
    @Test public void disabledStaysOff() {
        Shortcuts.prefs(app).edit().putBoolean("keepActive",false).commit();
        new StartupReceiver().onReceive(app,new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNull(shadowOf(app).getNextStartedService());
        assertTrue(jobs.getAllPendingJobs().isEmpty());
    }
    @Test public void periodicRecoveryStartsMissingServiceAndStopsWhenDisabled() {
        RecoveryJob.schedule(app);
        RecoveryJob job = Robolectric.setupService(RecoveryJob.class);
        assertFalse(job.onStartJob(null));
        assertNotNull(shadowOf(app).getNextStartedService());
        Shortcuts.prefs(app).edit().putBoolean("keepActive",false).commit();
        assertFalse(job.onStartJob(null));
        assertNull(shadowOf(app).getNextStartedService());
        assertTrue(jobs.getAllPendingJobs().isEmpty());
    }
    @Test public void tileRestoresWithoutOpeningMainScreen() {
        try (ActivityController<TileActivity> controller = Robolectric.buildActivity(TileActivity.class).create()) {
            assertEquals(new ComponentName(app, ShortcutService.class),shadowOf(app).getNextStartedService().getComponent());
        }
    }
    @Test public void stickyServicePromotesAndRestartsWithNullIntent() {
        ServiceController<ShortcutService> controller = Robolectric.buildService(ShortcutService.class).create();
        ShortcutService service = controller.get();
        assertTrue(ShortcutService.running);
        assertEquals(Service.START_STICKY,service.onStartCommand(null,0,1));
        assertNotNull(shadowOf(service).getLastForegroundNotification());
        assertFalse(Robolectric.setupService(RecoveryJob.class).onStartJob(null));
        assertNull(shadowOf(app).getNextStartedService());
        controller.destroy();
        assertFalse(ShortcutService.running);
    }
    @Test public void opensSettings() {
        try(ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            assertNotNull(controller.get().getWindow());
        }
    }

    @Test public void respectsStopInActiveApps() {
        RecoveryJob.schedule(app);
        shadowOf(app.getSystemService(ActivityManager.class)).addApplicationExitInfo(app.getPackageName(),200,ApplicationExitInfo.REASON_USER_REQUESTED,0);
        assertFalse(Robolectric.setupService(RecoveryJob.class).onStartJob(null));
        assertNull(shadowOf(app).getNextStartedService());
        assertTrue(jobs.getAllPendingJobs().isEmpty());
    }
    @Test public void recoversAfterLowMemory() {
        RecoveryJob.schedule(app);
        shadowOf(app.getSystemService(ActivityManager.class)).addApplicationExitInfo(app.getPackageName(),201,ApplicationExitInfo.REASON_LOW_MEMORY,0);
        assertFalse(Robolectric.setupService(RecoveryJob.class).onStartJob(null));
        assertNotNull(shadowOf(app).getNextStartedService());
        assertEquals(1,jobs.getAllPendingJobs().size());
    }
    @Test public void stopsBackupAfterPermissionChanges() {
        RecoveryJob.schedule(app);
        shadowOf(app.getSystemService(PowerManager.class)).setIgnoringBatteryOptimizations(app.getPackageName(),false);
        assertFalse(Robolectric.setupService(RecoveryJob.class).onStartJob(null));
        assertNull(shadowOf(app).getNextStartedService());
        assertTrue(jobs.getAllPendingJobs().isEmpty());
    }
    @Test public void activeShortcutAndKeepActiveOff() {
        Shortcuts.prefs(app).edit().putBoolean("keepActive",false).putBoolean("shake",true).commit();
        new StartupReceiver().onReceive(app,new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNotNull(shadowOf(app).getNextStartedService());
        assertTrue(jobs.getAllPendingJobs().isEmpty());
    }
}
