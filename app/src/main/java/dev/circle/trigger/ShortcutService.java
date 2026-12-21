package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.hardware.*;
import android.os.*;
import android.widget.*;

public final class ShortcutService extends Service implements SensorEventListener {
    static final String KEEP_ACTIVE = "keepActive";
    // Both the activity and the service run on the application main thread.
    static boolean running;
    static Runnable statusListener;

    private static void setRunning(boolean active) {
        running = active;
        if (statusListener != null) statusListener.run();
    }

    static boolean keepActive(SharedPreferences prefs) {
        return prefs.getBoolean(KEEP_ACTIVE,true);
    }

    private SharedPreferences prefs;
    private SensorManager sensors;
    private Motion detector;
    private boolean shake, back;
    private float threshold, shakeThreshold;

    static void sync(Context context) {
        Intent intent = new Intent(context,ShortcutService.class);
        if (needed(context,Shortcuts.prefs(context))) restore(context);
        else context.stopService(intent);
    }

    static void restore(Context context) {
        if (!needed(context,Shortcuts.prefs(context))) return;
        try {
            context.startForegroundService(new Intent(context,ShortcutService.class));
        } catch (IllegalStateException | SecurityException restricted) {
            // Leave preferences intact. The next foreground launch will retry.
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
        nm.createNotificationChannel(new NotificationChannel("controls","Active controls",NotificationManager.IMPORTANCE_MIN));
        PendingIntent setup = PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"controls")
                .setContentTitle("Trigger CTS is active").setContentText("Manage shortcuts")
                .setContentIntent(setup).setSmallIcon(R.drawable.search).setOngoing(true).build());
        setRunning(true);
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) {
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
        if (!motionEnabled(prefs) || !Shortcuts.unlocked(this)) return;
        back = prefs.getBoolean("back",false);
        shake = prefs.getBoolean("shake",false);
        threshold = prefs.getInt("tapThreshold",Motion.TAP_LOW);
        shakeThreshold = prefs.getInt("shakeThreshold",Motion.SHAKE_LOW);
        Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer == null) {
            prefs.edit().putBoolean("shake",false).putBoolean("back",false).apply();
            Toast.makeText(this,"Motion sensor unavailable",Toast.LENGTH_LONG).show();
            if (!needed(this,prefs)) stopSelf();
        } else if (sensors.registerListener(this,accelerometer,10000)) {
            detector = new Motion();
        } else {
            // Registration can fail temporarily. Retry on the next unlock or settings change.
            Toast.makeText(this,"Motion paused. Unlock or reopen Trigger CTS to retry.",Toast.LENGTH_SHORT).show();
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
