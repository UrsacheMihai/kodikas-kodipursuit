package org.kodikas.ftclib;

import org.junit.Test;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.localization.VisionMeasurement;
import org.kodikas.ftclib.math.Pose2d;

import static java.lang.Math.toRadians;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PoseEstimatorRecoveryTest {
    private static final double EPS = 1e-10;

    private static VisionMeasurement observation(double echoDeg, double opticalDeg, double ageSec) {
        VisionMeasurement m = new VisionMeasurement();
        m.set(0.10, 0.0, toRadians(echoDeg), ageSec, 1.0, 1.5, 7, 2, toRadians(opticalDeg), true);
        return m;
    }

    private static PoseEstimator pending(double headingDeg) {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, toRadians(headingDeg)));
        estimator.requestVisionHeadingReanchor();
        return estimator;
    }

    @Test
    public void automaticRecoveryConvergesOnOpticalYawAcrossWrap() {
        PoseEstimator estimator = pending(170.0);
        VisionMeasurement m = observation(170.0, -170.0, 0.0);
        assertTrue(estimator.fuseVision(m, 0.0, 0.5));
        assertEquals(toRadians(-177.0), estimator.getEstimatedPose().heading, EPS);
        assertTrue(estimator.isHeadingReanchorNeeded());
        for (int i = 0; i < 2; i++) {
            m.measuredFieldPose.heading = estimator.getEstimatedPose().heading;
            assertTrue(estimator.fuseVision(m, 0.0, 0.5));
        }
        assertEquals(toRadians(-170.8575), estimator.getEstimatedPose().heading, EPS);
        assertFalse(estimator.isHeadingReanchorNeeded());
        assertEquals(3, estimator.getVisionHeadingReanchorCount());
    }

    @Test
    public void bothPathsPreserveRotationSinceInterpolatedCapture() {
        for (boolean explicit : new boolean[]{true, false}) {
            PoseEstimator estimator = pending(170.0);
            for (int i = 1; i <= 3; i++) {
                assertTrue(estimator.updateOdometry(0.0, 0.0, toRadians(170 + 4 * i),
                        0.0, 0.0, toRadians(80.0), 0.05));
            }
            VisionMeasurement m = observation(176.0, -164.0, 0.075);
            if (explicit) {
                assertTrue(estimator.fuseVisionHeading(m, 2, 1.5, toRadians(80.0), 0.5));
                assertEquals(toRadians(-158.0), estimator.getEstimatedPose().heading, EPS);
                assertFalse(estimator.isHeadingReanchorNeeded());
            } else {
                assertTrue(estimator.fuseVision(m, toRadians(80.0), 0.5));
                assertEquals(toRadians(-165.0), estimator.getEstimatedPose().heading, EPS);
                assertTrue(estimator.isHeadingReanchorNeeded());
            }
        }
    }

    @Test
    public void echoAloneMayNudgeTranslationButNeverClearsAutomaticRecovery() {
        PoseEstimator estimator = pending(30.0);
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertTrue(estimator.fuseVision(observation(30.0, invalid, 0.01), 0.0, 0.5));
            assertTrue(estimator.isHeadingReanchorNeeded());
            assertEquals(0, estimator.getVisionHeadingReanchorCount());
            assertEquals(toRadians(30.0), estimator.getEstimatedPose().heading, EPS);
        }
        assertTrue(estimator.getEstimatedPose().x > 0.0);
    }

    @Test
    public void explicitRecoveryWaitsForCameraAndIndependentYaw() {
        PoseEstimator estimator = pending(30.0);
        assertFalse(estimator.fuseVisionHeading(null, 2, 1.5, 0.0, 0.5));
        assertFalse(estimator.fuseVisionHeading(new VisionMeasurement(), 2, 1.5, 0.0, 0.5));
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertFalse(estimator.fuseVisionHeading(observation(30.0, invalid, 0.01), 2, 1.5, 0.0, 0.5));
            assertTrue(estimator.isHeadingReanchorNeeded());
            assertEquals(0, estimator.getVisionHeadingReanchorCount());
        }
        assertTrue(estimator.fuseVisionHeading(observation(30.0, 60.0, 0.01), 2, 1.5, 0.0, 0.5));
        assertEquals(toRadians(60.0), estimator.getEstimatedPose().heading, EPS);
        assertFalse(estimator.isHeadingReanchorNeeded());
    }

    @Test
    public void singleTagCannotReanchorEvenWithFiniteFlippedYaw() {
        PoseEstimator estimator = pending(30.0);
        VisionMeasurement m = observation(30.0, -150.0, 0.01);
        m.tagCount = 1;
        assertTrue(estimator.fuseVision(m, 0.0, 0.5));
        assertFalse(estimator.fuseVisionHeading(m, 1, 1.5, 0.0, 0.5));
        assertFalse(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, 0.5));
        assertTrue(estimator.isHeadingReanchorNeeded());
        assertEquals(toRadians(30.0), estimator.getEstimatedPose().heading, EPS);
    }

    @Test
    public void captureDuringPitchTransitBlocksTranslationAndBothRecoveryPaths() {
        PoseEstimator estimator = pending(30.0);
        estimator.setVisionParameters(0.06, 0.015, 0.45, 0.220, 115.0);
        VisionMeasurement m = observation(30.0, 60.0, 0.080);
        assertFalse(estimator.fuseVision(m, 0.0, 0.299));
        assertFalse(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, 0.299));
        assertTrue(estimator.isHeadingReanchorNeeded());
        assertEquals(0.0, estimator.getEstimatedPose().x, EPS);
        assertTrue(estimator.fuseVision(m, 0.0, 0.301));
        assertEquals(toRadians(49.5), estimator.getEstimatedPose().heading, EPS);
    }

    @Test
    public void invalidTimingCannotBypassCaptureGateAndFixedCameraStillWorks() {
        PoseEstimator estimator = pending(30.0);
        VisionMeasurement m = observation(30.0, 60.0, 0.0);
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -0.01}) {
            m.latencySeconds = invalid;
            assertFalse(estimator.fuseVision(m, 0.0, 0.5));
            assertFalse(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, 0.5));
        }
        m.latencySeconds = 0.265;
        assertFalse(estimator.fuseVision(m, 0.0, 0.380));
        assertFalse(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, 0.380));
        assertFalse(estimator.fuseVision(m, 0.0, Double.NaN));
        assertFalse(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, Double.NaN));
        assertTrue(estimator.fuseVision(m, 0.0, Double.POSITIVE_INFINITY));
        assertTrue(estimator.fuseVisionHeading(m, 2, 1.5, 0.0, Double.POSITIVE_INFINITY));
    }

    @Test
    public void opticalObserverRequiresSettledPitchAtCapture() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.0, 0.0, 0.0));
        VisionMeasurement m = observation(0.0, 5.0, 0.060);
        for (int i = 0; i < 5; i++) {
            assertTrue(estimator.fuseVision(m, 0.0, 0.250));
        }
        assertEquals(0, estimator.getMt1HeadingCorrectionCount());
        for (int i = 0; i < 5; i++) {
            assertTrue(estimator.fuseVision(m, 0.0, 0.270));
        }
        assertEquals(1, estimator.getMt1HeadingCorrectionCount());
        assertEquals(toRadians(1.0), estimator.getEstimatedPose().heading, EPS);
    }
}
