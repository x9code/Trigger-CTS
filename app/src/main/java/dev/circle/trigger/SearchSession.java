package dev.circle.trigger;

/** Tracks only a search that this process requested. No event data is retained. */
final class SearchSession {
    private String source;
    private long requested;
    private boolean visible;
    private boolean shade;

    void start(String source, long now) {
        this.source = source;
        requested = now;
        visible = shade = false;
    }

    void reset() { source = null; visible = shade = false; }
    boolean tracking() { return source != null; }
    boolean visible() { return visible; }

    void window(String pkg, String name, long now) {
        if (source == null || now < requested) return;
        if (!visible && now - requested > 4500) {
            reset();
            return;
        }
        if ("com.google.android.googlequicksearchbox".equals(pkg)
                && "com.google.android.apps.search.lens.LensientActivity".equals(name)) {
            visible = true;
            shade = false;
        } else if (visible) {
            if ("com.android.systemui".equals(pkg)) shade = true;
            else reset();
        }
    }

    boolean matches(String trigger) { return visible && trigger.equals(source); }
    boolean canClose(String trigger) { return matches(trigger) && !shade; }
}
