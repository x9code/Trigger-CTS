package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.hardware.*;
import android.os.*;
import android.widget.*;

public final class ShortcutService extends Service implements SensorEventListener {
    static final String KEEP_ACTIVE = "keepActive";
    static final String CHANNEL = "controls";
    // Both the activity and the service run on the application main thread.
    static boolean running;
    static long startedAt;
    static Runnable statusListener;

    private static void setRunning(boolean active) {
        running = active;
        startedAt = active ? SystemClock.elapsedRealtime() : 0;
        if (statusListener != null) statusListener.run();
    }

    static boolean keepActive(SharedPreferences prefs) {
        return prefs.getBoolean(KEEP_ACTIVE,true);
    }

    private SharedPreferences prefs;
    private SensorManager sensors;
    private Motion detector;
    private static final int[] RETRY_MS = {1000,5000,15000};
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable retryMotion = this::listen;
    private int attempts;
    private boolean shake, back;
    private float threshold, shakeThreshold;

    static void sync(Context context) {
        Intent intent = new Intent(context,ShortcutService.class);
        SharedPreferences prefs = Shortcuts.prefs(context);
        if (!keepActive(prefs)) RecoveryJob.cancel(context);
        if (needed(context,prefs)) restore(context);
        else context.stopService(intent);
    }

    static void restore(Context context) {
        SharedPreferences prefs = Shortcuts.prefs(context);
        if (!needed(context,prefs)) return;
        // Arm recovery before the boot or update start, which Android may decline.
        if (keepActive(prefs)) RecoveryJob.schedule(context);
        try {
            context.startForegroundService(new Intent(context,ShortcutService.class));
        } catch (IllegalStateException | SecurityException restricted) {
            // Keep the saved shortcuts for the next permitted start.
            android.util.Log.w("TriggerCTS","Background start restricted",restricted);
        }
    }

    private static boolean needed(Context context,SharedPreferences p) {
        return keepActive(p) || motionEnabled(p)
                || (p.getBoolean("down",false) && VolumeService.enabled(context));
    }

    static boolean motionEnabled(SharedPreferences p) {
        return p.getBoolean("shake",false) || p.getBoolean("back",false);
    }

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) clear();
            else apply();
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        prefs = Shortcuts.prefs(this);
        sensors = getSystemService(SensorManager.class);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen,filter);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Active controls",NotificationManager.IMPORTANCE_LOW));
        PendingIntent setup = PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder notification = new Notification.Builder(this,CHANNEL)
                .setContentTitle(getString(R.string.notification_title,getString(R.string.app_name)))
                .setContentText("Manage shortcuts")
                .setContentIntent(setup).setSmallIcon(R.drawable.search)
                .setShowWhen(true).setUsesChronometer(true).setOngoing(true);
        if (Build.VERSION.SDK_INT >= 31)
            notification.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        try {
            startForeground(1,notification.build());
        } catch (IllegalStateException | SecurityException restricted) {
            // Android can reject promotion even after accepting startForegroundService().
            android.util.Log.w("TriggerCTS","Foreground promotion restricted",restricted);
            stopSelf();
            return;
        }
        setRunning(true);
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if (!running) { stopSelf(); return START_NOT_STICKY; }
        apply();
        return needed(this,prefs) ? START_STICKY : START_NOT_STICKY;
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        // Refresh registrations without starting another service from the background.
        apply();
        if (VolumeService.connected != null) VolumeService.connected.configure();
    }

    private void apply() {
        clear();
        if (!needed(this,prefs)) { stopSelf(); return; }
        attempts = 0;
        listen();
    }

    private void listen() {
        if (!motionEnabled(prefs) || !Shortcuts.unlocked(this)) return;
        back = prefs.getBoolean("back",false);
        shake = prefs.getBoolean("shake",false);
        threshold = prefs.getInt("tapThreshold",Motion.TAP_LOW);
        shakeThreshold = prefs.getInt("shakeThreshold",Motion.SHAKE_LOW);
        Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer != null && sensors.registerListener(this,accelerometer,10000)) {
            detector = new Motion();
        } else if (attempts < RETRY_MS.length) {
            // The sensor service may not be ready immediately after an unlock or restart.
            main.postDelayed(retryMotion,RETRY_MS[attempts++]);
        } else {
            Toast.makeText(this,getString(R.string.retry_motion,getString(R.string.tile_name)),Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (detector == null) return;
        float[] v = e.values;
        String name = detector.sample(e.timestamp/1000000L,v[0],v[1],v[2],back,shake,threshold,shakeThreshold);
        if (name != null) Shortcuts.fromService(this,name);
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}

    private void clear() {
        main.removeCallbacks(retryMotion);
        sensors.unregisterListener(this);
        detector = null;
    }

    @Override public void onDestroy() {
        setRunning(false);
        unregisterReceiver(screen);
        clear();
        super.onDestroy();
    }
}
