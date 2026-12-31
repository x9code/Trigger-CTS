package dev.circle.trigger;

// Accelerometer values in m/s². Z is perpendicular to the screen.
final class Motion {
    private float gx, gy, gz, lastX, lastY;
    private long last, tap, swing, quietUntil;
    private int swings;
    private long quietStart;

    static final int SHAKE_LOW = 19, SHAKE_MEDIUM = 16, SHAKE_HIGH = 13;
    static final int TAP_LOW = 10, TAP_MEDIUM = 8, TAP_HIGH = 6;

    MotionShortcut sample(long ms,float x,float y,float z,boolean back,boolean shake,float threshold,
                  float shakeThreshold) {
        if (last == 0 || ms-last > 300) {
            gx=x; gy=y; gz=z;
            tap=swing=swings=0;
            quietStart=ms;
            quietUntil=ms+350;
        }
        float blend = Math.min(1,(ms-last)/130f);
        last=ms;
        gx += blend*(x-gx);
        gy += blend*(y-gy);
        gz += blend*(z-gz);
        x-=gx; y-=gy; z-=gz;
        if (ms < quietUntil) return null;
        double lateral = Math.hypot(x,y);
        // Require three aligned peaks with alternating directions. Reject screen-normal bumps.
        if (shake && lateral > shakeThreshold && lateral > Math.abs(z)*1.3 && ms-swing >= 95) {
            if (ms-swing > 320) swings=0;
            if (swings == 0 || x*lastX+y*lastY < -0.75*lateral*Math.hypot(lastX,lastY)) {
                swing=ms;
                lastX=x; lastY=y;
                if (++swings >= 3) return match(ms,MotionShortcut.SHAKE);
            }
        }
        if (back) {
            if (lateral > 9) tap=0;
            if (Math.abs(z) < threshold*.45 && lateral < 5) {
                if (quietStart == 0) quietStart=ms;
            } else if (Math.abs(z) > threshold || lateral > 9) {
                // Require a settled interval before each impact to reject ringing.
                if (quietStart != 0 && ms-quietStart >= 55 && Math.abs(z) > threshold
                        && Math.abs(z) > lateral*1.9 && lateral <= 9) {
                    if (tap != 0 && ms-tap >= 155 && ms-tap <= 385)
                        return match(ms,MotionShortcut.TAP);
                    tap=ms;
                }
                quietStart=0;
            }
        }
        return null;
    }

    private MotionShortcut match(long ms,MotionShortcut gesture) {
        quietUntil=ms+900;
        quietStart=0;
        tap=swing=swings=0;
        return gesture;
    }
}
