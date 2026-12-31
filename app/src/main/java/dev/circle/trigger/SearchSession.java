package dev.circle.trigger;

/** Only a confirmed Circle to Search window can authorize a Back action. */
final class SearchSession {
    static final int OPEN_TIMEOUT_MS = 4500;
    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String LENS = "com.google.android.apps.search.lens.LensientActivity";

    private boolean tracking;
    private long requested,lastEvent;
    private boolean visible,shade;
    private int lensWindow;

    void start(long now) {
        reset();
        tracking = true;
        requested = lastEvent = now;
    }

    void reset() {
        tracking = false;
        visible = shade = false;
        lensWindow = -1;
    }

    boolean tracking() { return tracking; }
    boolean visible() { return visible; }
    boolean canClose() { return visible && !shade; }
    void covered() { shade = true; }

    static boolean isSearch(String pkg,String name) {
        return GOOGLE.equals(pkg) && LENS.equals(name);
    }

    void window(String pkg,String name,int windowId,long now) {
        if (!tracking() || now < lastEvent) return;
        lastEvent = now;
        if (!visible && now - requested > OPEN_TIMEOUT_MS) {
            reset();
            return;
        }
        if (isSearch(pkg,name)) {
            visible = true;
            lensWindow = windowId;
            shade = false;
        } else if (visible) {
            if ("com.android.systemui".equals(pkg)) {
                shade = true;
            } else if (GOOGLE.equals(pkg) && lensWindow >= 0 && windowId == lensWindow
                    && (name.startsWith("android.view.") || name.startsWith("android.widget."))) {
                // A pane can announce itself in the already confirmed search window.
                shade = false;
            } else {
                reset();
            }
        }
    }
}
