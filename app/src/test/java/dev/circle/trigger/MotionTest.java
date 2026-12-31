package dev.circle.trigger;

import org.junit.Test;
import static org.junit.Assert.*;

public class MotionTest {
    final Motion detector = new Motion();
    long now = 1000;

    private MotionShortcut sample(float x,float z) {
        now += 10;
        return detector.sample(now,x,9.8f,z,true,true,6,Motion.SHAKE_MEDIUM);
    }

    private void rest(int count) {
        for (int i=0;i<count;i++) assertNull(sample(0,0));
    }

    @Test public void doubleTapThenCooldown() {
        rest(50);
        assertNull(sample(0,12));
        rest(20);
        assertEquals(MotionShortcut.TAP,sample(0,12));
        rest(20);
        assertNull(sample(0,12));
        rest(20);
        assertNull(sample(0,12));
        rest(65);
        assertNull(sample(0,12));
        rest(20);
        assertEquals(MotionShortcut.TAP,sample(0,12));
    }

    @Test public void rejectsSingleBumpAndSlowTaps() {
        rest(50);
        for (int i=0;i<20;i++) assertNull(sample(0,23));
        rest(90);
        assertNull(sample(0,10));
        rest(50);
        assertNull(sample(0,10));
    }

    @Test public void requiresTwoReversals() {
        rest(50);
        assertNull(sample(19,0));
        rest(10);
        assertNull(sample(19,0));
        rest(10);
        assertNull(sample(-19,0));
        rest(10);
        assertEquals(MotionShortcut.SHAKE,sample(19,0));
    }

    @Test public void disabledInputsIgnored() {
        for (int i=0;i<200;i++) {
            float a = i%20 == 0 ? 20 : i%20 == 10 ? -20 : 0;
            assertNull(detector.sample(now+=10,a,9.8f,0,true,false,6,Motion.SHAKE_LOW));
            assertNull(detector.sample(now+=10,0,9.8f,a,false,true,6,Motion.SHAKE_LOW));
        }
    }

    private MotionShortcut sequence(float force, float threshold, int spacing, float depth) {
        Motion m = new Motion();
        for (int i=0;i<180;i++) {
            int n=i-50;
            float peak = n>=0 && n<=spacing*2 && n%spacing==0 ? (n==spacing ? -1 : 1) : 0;
            MotionShortcut result=m.sample(1000+i*10,force*peak,9.8f,depth*peak,false,true,6,threshold);
            if (result != null) return result;
        }
        return null;
    }

    private MotionShortcut taps(float force, float threshold, int spacing) {
        Motion m = new Motion();
        for (int i=0;i<110;i++) {
            float z = i==50 || i==50+spacing ? force : 0;
            MotionShortcut result=m.sample(1000+i*10,0,9.8f,z,true,false,threshold,Motion.SHAKE_LOW);
            if (result != null) return result;
        }
        return null;
    }

    @Test public void rejectsReboundsAndSoftImpacts() {
        assertNull(taps(14,Motion.TAP_LOW,13));
        assertNull(taps(14,Motion.TAP_LOW,42));
        assertNull(taps(8,Motion.TAP_LOW,23));
        assertEquals(MotionShortcut.TAP,taps(8,Motion.TAP_HIGH,23));
        assertEquals(MotionShortcut.TAP,taps(10,Motion.TAP_MEDIUM,23));
        assertEquals(MotionShortcut.TAP,taps(14,Motion.TAP_LOW,23));
    }

    @Test public void independentShakeSensitivity() {
        assertNull(sequence(16,Motion.SHAKE_LOW,14,0));
        assertNull(sequence(16,Motion.SHAKE_MEDIUM,14,0));
        assertEquals(MotionShortcut.SHAKE,sequence(16,Motion.SHAKE_HIGH,14,0));
        assertEquals(MotionShortcut.SHAKE,sequence(19,Motion.SHAKE_MEDIUM,14,0));
        assertNull(sequence(19,Motion.SHAKE_LOW,14,0));
        assertEquals(MotionShortcut.SHAKE,sequence(24,Motion.SHAKE_LOW,14,0));
    }

    @Test public void rejectsSlowMotionAndScreenImpacts() {
        assertNull(sequence(24,Motion.SHAKE_LOW,38,0));
        assertNull(sequence(24,Motion.SHAKE_LOW,14,30));
        assertNull(sequence(7,Motion.SHAKE_HIGH,14,0));
    }

    @Test public void sensitivityPreservesPresetsAndEveryStepChangesForce() {
        assertEquals(Motion.TAP_LOW,MotionShortcut.TAP.threshold(0),0);
        assertEquals(Motion.TAP_MEDIUM,MotionShortcut.TAP.threshold(50),0);
        assertEquals(Motion.TAP_HIGH,MotionShortcut.TAP.threshold(100),0);
        assertEquals(Motion.SHAKE_LOW,MotionShortcut.SHAKE.threshold(0),0);
        assertEquals(Motion.SHAKE_MEDIUM,MotionShortcut.SHAKE.threshold(50),0);
        assertEquals(Motion.SHAKE_HIGH,MotionShortcut.SHAKE.threshold(100),0);
        for (MotionShortcut gesture : MotionShortcut.values()) {
            for (int i=1;i<=100;i++) assertTrue(gesture.threshold(i)<gesture.threshold(i-1));
        }
    }

    @Test public void intermediateSensitivityAffectsRealGestures() {
        assertNull(taps(9,MotionShortcut.TAP.threshold(35),23));
        assertEquals(MotionShortcut.TAP,taps(9,MotionShortcut.TAP.threshold(48),23));
        assertNull(sequence(16,MotionShortcut.SHAKE.threshold(60),14,0));
        assertEquals(MotionShortcut.SHAKE,sequence(16,MotionShortcut.SHAKE.threshold(85),14,0));
    }
}
