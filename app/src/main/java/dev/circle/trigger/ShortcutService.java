package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.hardware.*;
import android.os.*;
import android.widget.*;

public final class ShortcutService extends Service implements SensorEventListener {
    private SharedPreferences prefs;
    private SensorManager sensors;
    private Motion detector;
    private boolean shake, back;
    private float threshold, shakeThreshold;
    private long blockedUntil;

    static boolean needed(SharedPreferences p) {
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
                .setContentTitle("Trigger CTS is active").setContentText("Manage motion shortcuts")
                .setContentIntent(setup).setSmallIcon(R.drawable.search).setOngoing(true).build());
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) {
        apply();
        return START_STICKY;
    }

    private void apply() {
        clear();
        if (!needed(prefs)) { stopSelf(); return; }
        if (!Shortcuts.unlocked(this)) return;
        back = prefs.getBoolean("back",false);
        shake = prefs.getBoolean("shake",false);
        threshold = prefs.getInt("tapThreshold",Motion.TAP_LOW);
        shakeThreshold = prefs.getInt("shakeThreshold",Motion.SHAKE_LOW);
        if (back || shake) {
            detector = new Motion();
            Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accelerometer == null || !sensors.registerListener(this,accelerometer,10000)) {
                prefs.edit().putBoolean("shake",false).putBoolean("back",false).apply();
                Toast.makeText(this,"Motion sensor unavailable",Toast.LENGTH_LONG).show();
            }
        }
        if (!needed(prefs)) stopSelf();
    }

    private void fire(String source) {
        if (SystemClock.uptimeMillis() < blockedUntil || !Shortcuts.unlocked(this)) return;
        blockedUntil = SystemClock.uptimeMillis()+2500;
        Shortcuts.fromService(this,source);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (detector == null) return;
        float[] v = e.values;
        String name = detector.sample(e.timestamp/1000000L,v[0],v[1],v[2],back,shake,threshold,shakeThreshold);
        if (name != null) fire(name);
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}

    private void clear() {
        sensors.unregisterListener(this);
        detector = null;
    }

    @Override public void onDestroy() {
        unregisterReceiver(screen);
        clear();
        super.onDestroy();
    }
}
