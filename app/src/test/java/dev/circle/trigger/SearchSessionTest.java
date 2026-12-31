package dev.circle.trigger;

import org.junit.Test;
import static org.junit.Assert.*;

public class SearchSessionTest {
    private static final String GOOGLE="com.google.android.googlequicksearchbox";
    private static final String LENS="com.google.android.apps.search.lens.LensientActivity";
    private final SearchSession session = new SearchSession();

    @Test public void onlyConfirmedSearchCanClose() {
        session.start(100);
        assertFalse(session.canClose());
        session.window(GOOGLE,LENS,7,350);
        assertTrue(session.canClose());
        session.reset();
        assertFalse(session.canClose());
    }

    @Test public void manualDismissalOrAppSwitchClearsSearch() {
        session.start(100);
        session.window(GOOGLE,LENS,7,200);
        session.window("other.app","other.Activity",12,201);
        assertFalse(session.canClose());
        session.window(GOOGLE,LENS,7,300);
        assertFalse(session.canClose());
    }

    @Test public void ignoreOldOrUnrelatedWindows() {
        session.start(100);
        session.window(GOOGLE,LENS,7,99);
        session.window("other.app",LENS,7,200);
        session.window(GOOGLE,"OtherActivity",7,300);
        session.window(GOOGLE,LENS,7,6000);
        assertFalse(session.canClose());
    }

    @Test public void systemShadeNeedsFreshConfirmation() {
        session.start(100);
        session.window(GOOGLE,LENS,7,200);
        session.window("com.android.systemui","Shade",9,300);
        assertFalse(session.canClose());
        session.window(GOOGLE,LENS,7,280);
        assertFalse(session.canClose());
        session.window(GOOGLE,LENS,7,500);
        assertTrue(session.canClose());
    }

    @Test public void paneUpdatesOnlyCountInsideConfirmedLensWindow() {
        session.start(100);
        session.window(GOOGLE,LENS,7,200);
        session.window(GOOGLE,"android.widget.FrameLayout",7,250);
        assertTrue(session.canClose());
        session.window(GOOGLE,"android.widget.FrameLayout",8,300);
        assertFalse(session.canClose());
    }
}
