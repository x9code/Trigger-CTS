package dev.circle.trigger;

import android.content.SharedPreferences;

// Higher sensitivity needs less force. Keep the same range as the original presets.
enum MotionShortcut {
    TAP("Back tap","back","tap",Motion.TAP_LOW,Motion.TAP_HIGH),
    SHAKE("Shake","shake","shake",Motion.SHAKE_LOW,Motion.SHAKE_HIGH);

    final String title,key,screenshotKey;
    private final String percentKey,legacyKey;
    private final int low,high;

    MotionShortcut(String title,String key,String name,int low,int high) {
        this.title = title;
        this.key = key;
        screenshotKey = key+"Screenshot";
        percentKey = name+"Sensitivity";
        legacyKey = name+"Threshold";
        this.low = low;
        this.high = high;
    }

    boolean screenshot(SharedPreferences prefs) {
        return prefs.getBoolean(screenshotKey,false);
    }

    int percent(SharedPreferences prefs) {
        // Old versions stored the acceleration threshold as an integer.
        int legacy = prefs.getInt(legacyKey,low);
        int fallback = Math.round(100f*(low-legacy)/(low-high));
        return Math.max(0,Math.min(100,prefs.getInt(percentKey,fallback)));
    }

    void save(SharedPreferences prefs,int percent) {
        prefs.edit().putInt(percentKey,percent).apply();
    }

    float threshold(SharedPreferences prefs) {
        return threshold(percent(prefs));
    }

    float threshold(int percent) {
        return low - (low-high)*percent/100f;
    }
}
