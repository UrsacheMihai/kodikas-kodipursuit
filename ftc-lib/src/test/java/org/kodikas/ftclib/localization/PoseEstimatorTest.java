package org.kodikas.ftclib.localization;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.kodikas.ftclib.math.Pose2d;

public class PoseEstimatorTest {

    private static final double EPS = 1.0e-9;
    private static final double SETTLED_PITCH_SEC = 0.50;
    private static final double DT_TEN_MS = 0.010;

    private static final Object THREAD_MX_BEAN;
    private static final Method GET_THREAD_ALLOCATED_BYTES_METHOD;

    static {
        Object bean = null;
        Method allocMethod = null;
        try {
            Class<?> mfClass = Class.forName("java.lang.management.ManagementFactory");
            bean = mfClass.getMethod("getThreadMXBean").invoke(null);
            if (bean != null) {
                Class<?> sunBeanInterface = Class.forName("com.sun.management.ThreadMXBean");
                allocMethod = sunBeanInterface.getMethod("getThreadAllocatedBytes", long.class);
            }
        } catch (Exception ignored) {
        }
        THREAD_MX_BEAN = bean;
        GET_THREAD_ALLOCATED_BYTES_METHOD = allocMethod;
    }

    private static long getCurrentThreadAllocatedBytes(Object[] preboxedThreadIdArg) {
        if (THREAD_MX_BEAN == null || GET_THREAD_ALLOCATED_BYTES_METHOD == null) {
            return -1L;
        }
        try {
            Object res = GET_THREAD_ALLOCATED_BYTES_METHOD.invoke(THREAD_MX_BEAN, preboxedThreadIdArg);
            if (res instanceof Long) {
                return ((Long) res).longValue();
            }
        } catch (Exception ignored) {
        }
        return -1L;
    }

    private static List<Object> captureObjectFieldReferences(Object target) throws IllegalAccessException {
        Field[] fields = target.getClass().getDeclaredFields();
        List<Object> refs = new ArrayList<Object>(fields.length);
        for (int i = 0; i < fields.length; i++) {
            Field f = fields[i];
            if (!f.getType().isPrimitive()) {
                f.setAccessible(true);
                refs.add(f.get(target));
            }
        }
        return refs;
    }

    private static void assertFieldReferencesIdentical(Object target, List<Object> beforeRefs)
            throws IllegalAccessException {
        List<Object> afterRefs = captureObjectFieldReferences(target);
        assertEquals(beforeRefs.size(), afterRefs.size());
        for (int i = 0; i < beforeRefs.size(); i++) {
            assertSame(beforeRefs.get(i), afterRefs.get(i));
        }
    }

    private static void setObservation(
            VisionMeasurement m,
            double x,
            double y,
            double headingRad,
            double latencySec,
            int tagCount) {
        m.set(x, y, headingRad, latencySec, 1.2, 1.5, 10, tagCount, headingRad, true);
    }

    @Test
    public void defaultSnapDisabledPreservesOutlierRejection() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.50, 0.50, 0.0));
        VisionMeasurement obs = new VisionMeasurement();
        setObservation(obs, 2.00, 0.50, 0.0, 0.020, 2);

        for (int i = 0; i < 5; i++) {
            assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        }
        assertEquals(0.50, estimator.getEstimatedPose().x, EPS);
        assertEquals(0.50, estimator.getEstimatedPose().y, EPS);
        assertEquals(0, estimator.getVisionSnapCount());
        assertEquals(0, estimator.getVisionAcceptedCount());
        assertEquals(5, estimator.getVisionRejectedCount());

        estimator.setVisionSnapParameters(2, 3, 0.15);
        estimator.setVisionSnapParameters(0, 0, 0.15);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0.50, estimator.getEstimatedPose().x, EPS);
        assertEquals(0, estimator.getVisionSnapCount());

        estimator.setVisionSnapParameters(0, 3, Double.NaN);
        for (int i = 0; i < 3; i++) {
            assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        }
        assertEquals(0, estimator.getVisionSnapCount());

        estimator.setVisionSnapParameters(0, 3, -0.05);
        for (int i = 0; i < 3; i++) {
            assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        }
        assertEquals(0, estimator.getVisionSnapCount());
    }

    @Test
    public void multiTagSnapAppliesFullCorrectionAndShiftsHistoryRing() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(2, 3, 0.15);
        for (int k = 1; k <= 6; k++) {
            assertTrue(estimator.updateOdometry(0.02 * k, 0.0, 0.0, 2.0, 0.0, 0.0, DT_TEN_MS));
        }
        assertEquals(0.12, estimator.getEstimatedPose().x, EPS);

        VisionMeasurement multiTag = new VisionMeasurement();
        // Observation captured 30 ms ago (when estimated pose was x = 0.06 m) sees true x = 1.56 m, y = -0.30 m
        setObservation(multiTag, 1.56, -0.30, 0.0, 0.030, 2);
        assertTrue(estimator.fuseVision(multiTag, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1.62, estimator.getEstimatedPose().x, EPS);
        assertEquals(-0.30, estimator.getEstimatedPose().y, EPS);
        assertEquals(1, estimator.getVisionSnapCount());
        assertEquals(1, estimator.getVisionAcceptedCount());
        assertEquals(0, estimator.getVisionRejectedCount());

        // Subsequent delayed frame from 40 ms ago (shifted pose x = 0.04 + 1.50 = 1.54 m, y = -0.30 m)
        // must produce zero residual drag because history ring shifted with the snap
        VisionMeasurement delayedFollowUp = new VisionMeasurement();
        setObservation(delayedFollowUp, 1.54, -0.30, 0.0, 0.040, 1);
        assertTrue(estimator.fuseVision(delayedFollowUp, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1.62, estimator.getEstimatedPose().x, EPS);
        assertEquals(-0.30, estimator.getEstimatedPose().y, EPS);
        assertEquals(1, estimator.getVisionSnapCount());
        assertEquals(2, estimator.getVisionAcceptedCount());
    }

    @Test
    public void multiTagSnapStillRunsHeadingReanchorWhenRequested() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(2, 3, 0.15);
        estimator.requestVisionHeadingReanchor();

        VisionMeasurement obs = new VisionMeasurement();
        obs.set(1.50, 0.25, 0.0, 0.0, 1.2, 1.5, 10, 2, Math.toRadians(30.0), true);
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1.50, estimator.getEstimatedPose().x, EPS);
        assertEquals(0.25, estimator.getEstimatedPose().y, EPS);
        assertEquals(Math.toRadians(30.0 * 0.65), estimator.getEstimatedPose().heading, EPS);
        assertEquals(1, estimator.getVisionSnapCount());
        assertEquals(1, estimator.getVisionHeadingReanchorCount());
    }

    @Test
    public void threeConsistentStationarySingleTagFramesSnapAndInconsistentJumpResets() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(2, 3, 0.15);
        VisionMeasurement obs = new VisionMeasurement();

        setObservation(obs, 1.50, 0.0, 0.0, 0.010, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0.0, estimator.getEstimatedPose().x, EPS);
        assertEquals(0, estimator.getVisionSnapCount());
        assertEquals(1, estimator.getVisionRejectedCount());

        setObservation(obs, 1.58, 0.03, 0.0, 0.010, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0.0, estimator.getEstimatedPose().x, EPS);
        assertEquals(0, estimator.getVisionSnapCount());
        assertEquals(2, estimator.getVisionRejectedCount());

        // Jump beyond 0.15 m of the first streak anchor (1.50, 0.0) resets streak to 1
        setObservation(obs, 1.66, 0.0, 0.0, 0.010, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0.0, estimator.getEstimatedPose().x, EPS);
        assertEquals(0, estimator.getVisionSnapCount());
        assertEquals(3, estimator.getVisionRejectedCount());

        // Two more frames consistent with new anchor (1.66, 0.0) complete the 3-frame streak
        setObservation(obs, 1.70, 0.02, 0.0, 0.010, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        setObservation(obs, 1.62, -0.02, 0.0, 0.010, 1);
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1.62, estimator.getEstimatedPose().x, EPS);
        assertEquals(-0.02, estimator.getEstimatedPose().y, EPS);
        assertEquals(1, estimator.getVisionSnapCount());
        assertEquals(1, estimator.getVisionAcceptedCount());

        // Next identical frame is within outlier gate and causes zero extra snap or drift
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1.62, estimator.getEstimatedPose().x, EPS);
        assertEquals(-0.02, estimator.getEstimatedPose().y, EPS);
        assertEquals(1, estimator.getVisionSnapCount());
    }

    @Test
    public void threeConsistentMovingSingleTagFramesSnapUsingResidualInvarianceAndShiftHistory() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(2, 3, 0.15);
        VisionMeasurement obs = new VisionMeasurement();
        double offsetX = 1.50;
        double offsetY = -0.40;
        double vx = 1.20;
        double stepX = vx * DT_TEN_MS;

        for (int k = 1; k <= 5; k++) {
            assertTrue(estimator.updateOdometry(stepX * k, 0.0, 0.0, vx, 0.0, 0.0, DT_TEN_MS));
        }

        // Frame 1 (latency 20 ms -> refX = 0.036): sees true pose at 0.036 + 1.50
        setObservation(obs, 0.036 + offsetX, offsetY, 0.0, 0.020, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));

        // Move forward 0.024 m across 2 ticks; frame 2 sees moved true pose (same residual)
        assertTrue(estimator.updateOdometry(stepX * 6, 0.0, 0.0, vx, 0.0, 0.0, DT_TEN_MS));
        assertTrue(estimator.updateOdometry(stepX * 7, 0.0, 0.0, vx, 0.0, 0.0, DT_TEN_MS));
        setObservation(obs, 0.060 + offsetX, offsetY, 0.0, 0.020, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));

        // Move forward another 0.024 m; frame 3 completes streak and snaps cleanly
        assertTrue(estimator.updateOdometry(stepX * 8, 0.0, 0.0, vx, 0.0, 0.0, DT_TEN_MS));
        assertTrue(estimator.updateOdometry(stepX * 9, 0.0, 0.0, vx, 0.0, 0.0, DT_TEN_MS));
        setObservation(obs, 0.084 + offsetX, offsetY, 0.0, 0.020, 1);
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));

        double expectedX = stepX * 9 + offsetX;
        assertEquals(expectedX, estimator.getEstimatedPose().x, EPS);
        assertEquals(offsetY, estimator.getEstimatedPose().y, EPS);
        assertEquals(1, estimator.getVisionSnapCount());

        // Pre-snap delayed observation (40 ms ago -> estPose x = stepX*5 = 0.060, shifted = 1.560) has zero drag
        setObservation(obs, 0.060 + offsetX, offsetY, 0.0, 0.040, 1);
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(expectedX, estimator.getEstimatedPose().x, EPS);
        assertEquals(offsetY, estimator.getEstimatedPose().y, EPS);
    }

    @Test
    public void inGateFrameResetPoseAndOverflowGuardClearStreakSafely() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(0, 3, 0.15);
        VisionMeasurement obs = new VisionMeasurement();

        setObservation(obs, 1.50, 0.0, 0.0, 0.0, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));

        // In-gate observation clears pending streak
        setObservation(obs, 0.05, 0.0, 0.0, 0.0, 1);
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        setObservation(obs, 1.50, 0.0, 0.0, 0.0, 1);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0, estimator.getVisionSnapCount());

        // Two frames followed by resetPose must not allow 3rd post-reset frame to snap
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        estimator.resetPose(0.0, 0.0, 0.0);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(0, estimator.getVisionSnapCount());

        // Multi-tag disabled (minMultiTagCount = 0) routes tagCount = 2 through streak gate
        setObservation(obs, 1.50, 0.0, 0.0, 0.0, 2);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertTrue(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1, estimator.getVisionSnapCount());

        // Non-finite discrepancy overflow guard
        setObservation(obs, Double.MAX_VALUE, 0.0, 0.0, 0.0, 2);
        estimator.resetPose(-Double.MAX_VALUE, 0.0, 0.0);
        assertFalse(estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC));
        assertEquals(1, estimator.getVisionSnapCount());
    }

    @Test
    public void visionSnapHotLoopAllocatesZeroBytesPerTick() throws IllegalAccessException {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        estimator.setVisionSnapParameters(2, 3, 0.15);
        VisionMeasurement obs = new VisionMeasurement();

        runSnapHotLoopBatch(estimator, obs, 12_000);
        List<Object> beforeRefs = captureObjectFieldReferences(estimator);
        assertTrue(estimator.getVisionSnapCount() >= 3_000);

        Object[] threadIdArg = new Object[] {Long.valueOf(Thread.currentThread().getId())};
        for (int w = 0; w < 256; w++) {
            getCurrentThreadAllocatedBytes(threadIdArg);
        }
        long p0 = getCurrentThreadAllocatedBytes(threadIdArg);
        long p1 = getCurrentThreadAllocatedBytes(threadIdArg);
        long probeOverhead = Math.max(0L, p1 - p0);

        long bestBytes = Long.MAX_VALUE;
        for (int trial = 0; trial < 3; trial++) {
            long before = getCurrentThreadAllocatedBytes(threadIdArg);
            runSnapHotLoopBatch(estimator, obs, 10_000);
            long after = getCurrentThreadAllocatedBytes(threadIdArg);
            if (before >= 0L && after >= 0L) {
                long net = Math.max(0L, (after - before) - probeOverhead);
                if (net < bestBytes) {
                    bestBytes = net;
                }
                if (bestBytes <= 256L) {
                    break;
                }
            } else {
                bestBytes = -1L;
                break;
            }
        }

        if (bestBytes >= 0L) {
            assertEquals(0L, bestBytes / 10_000L);
            assertTrue(bestBytes <= 256L);
        }
        assertFieldReferencesIdentical(estimator, beforeRefs);
    }

    private static void runSnapHotLoopBatch(
            PoseEstimator estimator,
            VisionMeasurement obs,
            int ticks) {
        double rawX = estimator.getLastRawPinpointPose().x;
        for (int i = 0; i < ticks; i++) {
            int phase = i & 7;
            rawX += 0.001;
            estimator.updateOdometry(rawX, 0.0, 0.0, 0.10, 0.0, 0.0, DT_TEN_MS);
            double estX = estimator.getEstimatedPose().x;
            double estY = estimator.getEstimatedPose().y;
            if (phase == 0) {
                setObservation(obs, estX + 1.20, estY + 0.20, 0.0, 0.010, 2);
                estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC);
            } else if (phase == 2 || phase == 3 || phase == 4) {
                setObservation(obs, estX + 1.00, estY - 0.10, 0.0, 0.010, 1);
                estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC);
            } else if (phase == 6) {
                setObservation(obs, estX + 0.05, estY, 0.0, 0.010, 1);
                estimator.fuseVision(obs, 0.0, SETTLED_PITCH_SEC);
            }
        }
    }

    @Test
    public void shortBadReadClearsItsOwnHeadingMark() {
        double[][] badReads = {
                {Double.NaN, 1.0, 0.2}, {1.5, 1.0, 0.2}, {1.0, 1.0, 1.4}};
        for (double[] bad : badReads) {
            PoseEstimator estimator = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.2));
            assertTrue(sample(estimator, 1.0, 1.0, 0.2));
            assertFalse(sample(estimator, bad[0], bad[1], bad[2]));
            assertTrue(estimator.isHeadingReanchorNeeded());
            assertTrue(sample(estimator, 1.0, 1.0, 0.2));
            assertFalse(estimator.isHeadingReanchorNeeded());
            assertEquals(1.0, estimator.getEstimatedPose().x, EPS);
            assertEquals(0.2, estimator.getEstimatedPose().heading, EPS);
        }
    }

    @Test
    public void permanentJumpKeepsHeadingMark() {
        double[][] jumps = {{1.5, 1.0, 0.2}, {1.0, 1.0, 1.4}};
        for (double[] jump : jumps) {
            PoseEstimator estimator = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.2));
            assertTrue(sample(estimator, 1.0, 1.0, 0.2));
            for (int i = 0; i < 20; i++) {
                sample(estimator, jump[0], jump[1], jump[2]);
                assertTrue(estimator.isHeadingReanchorNeeded());
            }
        }
    }

    @Test
    public void longBadReadOrExplicitRequestKeepsHeadingMark() {
        PoseEstimator longFault = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.2));
        assertTrue(sample(longFault, 1.0, 1.0, 0.2));
        for (int i = 0; i <= PoseEstimator.MAX_CONSECUTIVE_GLITCH_COAST_TICKS; i++) {
            assertFalse(sample(longFault, Double.NaN, 1.0, 0.2));
        }
        assertTrue(sample(longFault, 1.0, 1.0, 0.2));
        assertTrue(longFault.isHeadingReanchorNeeded());

        PoseEstimator requested = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.2));
        assertTrue(sample(requested, 1.0, 1.0, 0.2));
        assertFalse(sample(requested, Double.NaN, 1.0, 0.2));
        requested.requestVisionHeadingReanchor();
        assertTrue(sample(requested, 1.0, 1.0, 0.2));
        assertTrue(requested.isHeadingReanchorNeeded());

        PoseEstimator earlier = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.2));
        earlier.requestVisionHeadingReanchor();
        assertFalse(sample(earlier, Double.NaN, 1.0, 0.2));
        assertTrue(sample(earlier, 1.0, 1.0, 0.2));
        assertTrue(earlier.isHeadingReanchorNeeded());
    }

    private static boolean sample(PoseEstimator estimator, double x, double y, double heading) {
        return estimator.updateOdometry(x, y, heading, 0.0, 0.0, 0.0, DT_TEN_MS);
    }
}
