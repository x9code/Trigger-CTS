package dev.circle.trigger;

import android.app.ApplicationExitInfo;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecoveryJobTest {
    @Test public void respectsBackgroundRestrictionsEvenWithExemption() {
        for (int sdk : new int[]{28,30,31,36,37}) {
            assertFalse(RecoveryJob.allowed(sdk,true,true));
            assertFalse(RecoveryJob.allowed(sdk,true,false));
        }
    }

    @Test public void requiresExemptionFromAndroid12() {
        assertTrue(RecoveryJob.allowed(28,false,false));
        assertTrue(RecoveryJob.allowed(30,false,false));
        assertFalse(RecoveryJob.allowed(31,false,false));
        assertTrue(RecoveryJob.allowed(31,false,true));
        assertFalse(RecoveryJob.allowed(37,false,false));
        assertTrue(RecoveryJob.allowed(37,false,true));
    }

    @Test public void leavesStopsAndCrashesForManualRecovery() {
        assertFalse(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_USER_REQUESTED));
        assertFalse(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_USER_STOPPED));
        assertFalse(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_CRASH));
        assertFalse(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_CRASH_NATIVE));
        assertFalse(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_ANR));
    }

    @Test public void canRecoverFromSystemProcessDeath() {
        assertTrue(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_LOW_MEMORY));
        assertTrue(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_SIGNALED));
        assertTrue(RecoveryJob.shouldRetry(ApplicationExitInfo.REASON_UNKNOWN));
    }
}
