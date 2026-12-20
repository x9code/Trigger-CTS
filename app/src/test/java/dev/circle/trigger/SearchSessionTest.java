package dev.circle.trigger;

import org.junit.Test;
import static org.junit.Assert.*;

public class SearchSessionTest {
    private static final String GOOGLE="com.google.android.googlequicksearchbox";
    private static final String LENS="com.google.android.apps.search.lens.LensientActivity";
    private final SearchSession session = new SearchSession();

    @Test public void onlySameTriggerAfterConfirmedSearch() {
        for (String source : new String[]{"Quick Settings","Back tap","Shake","Double Volume Down","Test button"}) {
            session.start(source,100);
            assertFalse(session.canClose(source));
            session.window(GOOGLE,LENS,350);
            assertTrue(session.canClose(source));
            assertFalse(session.canClose("different"));
            session.reset();
            assertFalse(session.canClose(source));
        }
    }

    @Test public void manualDismissalOrAppSwitchClearsSearch() {
        session.start("Shake",100);
        session.window(GOOGLE,LENS,200);
        session.window("other.app","other.Activity",201);
        assertFalse(session.canClose("Shake"));
        session.window(GOOGLE,LENS,300);
        assertFalse(session.canClose("Shake"));
    }

    @Test public void ignoreOldOrUnrelatedWindows() {
        session.start("Shake",100);
        session.window(GOOGLE,LENS,99);
        session.window("other.app",LENS,200);
        session.window(GOOGLE,"OtherActivity",300);
        session.window(GOOGLE,LENS,6000);
        assertFalse(session.canClose("Shake"));
    }

    @Test public void systemShadeNeedsFreshConfirmation() {
        session.start("Quick Settings",100);
        session.window(GOOGLE,LENS,200);
        session.window("com.android.systemui","Shade",300);
        assertFalse(session.canClose("Quick Settings"));
        session.window(GOOGLE,LENS,500);
        assertTrue(session.canClose("Quick Settings"));
    }
}
