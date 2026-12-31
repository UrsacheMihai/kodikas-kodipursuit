package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.kodikas.ftclib.calibration.ImuYawScalarCalibrator;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.math.Pose2d;

/** Lost sensor readings and missed tag crossings, from the bug hunt of December 2026. */
public class BugHuntFourTest {

    private static final double DT = 0.01;

    private final PoseEstimator estimator = new PoseEstimator();
    private final Pose2d pose = new Pose2d();
    private double x;
    private double heading;

    private void drive(double speed, double turnRate, int loops) {
        for (int i = 0; i < loops; i++) {
            x += speed * DT;
            heading += turnRate * DT;
            assertTrue(estimator.updateOdometry(x, 0.0, heading, speed, 0.0, turnRate, DT));
        }
    }

    @Test
    public void nothingIsLostWhenTheSensorIsSilentWhileTheRobotDrives() {
        for (double silent : new double[] {0.05, 0.13, 0.15, 0.19, 0.30, 0.45}) {
            for (double speed : new double[] {0.5, 1.7, 2.2}) {
                estimator.resetPose(0.0, 0.0, 0.0);
                x = 0.0;
                heading = 0.0;
                drive(speed, 0.0, 20);
                estimator.addMissedTime(silent);
                x += speed * silent;
                assertTrue(estimator.updateOdometry(x, 0.0, 0.0, speed, 0.0, 0.0, 0.0));
                drive(speed, 0.0, 5);
                estimator.getEstimatedPoseInto(pose);
                assertEquals(silent + " s at " + speed, x, pose.x, 1.0e-9);
                assertFalse(estimator.isHeadingReanchorNeeded());
            }
        }
    }

    @Test
    public void nothingIsLostInOneVeryLongLoop() {
        estimator.resetPose(0.0, 0.0, 0.0);
        drive(1.85, 0.0, 20);
        x += 1.85 * 0.30;
        estimator.addMissedTime(0.20);
        assertTrue(estimator.updateOdometry(x, 0.0, 0.0, 1.85, 0.0, 0.0, 0.10));
        estimator.getEstimatedPoseInto(pose);
        assertEquals(x, pose.x, 1.0e-9);
    }

    @Test
    public void aTurnDuringTheGapIsKept() {
        estimator.resetPose(0.0, 0.0, 0.0);
        drive(0.0, 6.0, 20);
        heading += 6.0 * 0.15;
        estimator.addMissedTime(0.15);
        assertTrue(estimator.updateOdometry(0.0, 0.0, heading, 0.0, 0.0, 6.0, 0.0));
        estimator.getEstimatedPoseInto(pose);
        assertEquals(Math.toDegrees(heading), Math.toDegrees(pose.heading), 1.0e-6);
    }

    @Test
    public void aTurnThatCanNoLongerBeReadIsStillRefused() {
        estimator.resetPose(0.0, 0.0, 0.0);
        drive(0.0, 8.0, 5);
        heading += 8.0 * 0.45;
        estimator.addMissedTime(0.45);
        assertFalse(estimator.updateOdometry(0.0, 0.0, heading, 0.0, 0.0, 8.0, 0.0));
    }

    @Test
    public void aJumpOfAStandingRobotIsStillRefused() {
        estimator.resetPose(1.0, 1.0, 0.0);
        x = 1.0;
        for (int i = 0; i < 10; i++) {
            assertTrue(estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, DT));
        }
        estimator.addMissedTime(0.30);
        assertFalse(estimator.updateOdometry(0.75, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0));
        estimator.getEstimatedPoseInto(pose);
        assertEquals(1.0, pose.x, 1.0e-9);
    }

    @Test
    public void aJumpWithoutAGapIsStillRefusedWhileDriving() {
        estimator.resetPose(0.0, 0.0, 0.0);
        drive(2.0, 0.0, 20);
        assertFalse(estimator.updateOdometry(x + 0.23, 0.0, 0.0, 2.0, 0.0, 0.0, DT));
    }

    @Test
    public void aRunWithAMissedTagIsRefused() {
        for (int missed : new int[] {0, 7}) {
            ImuYawScalarCalibrator calibrator = new ImuYawScalarCalibrator();
            assertEquals(missed == 0, spin(calibrator, 1.0, missed) && calibrator.latchOpticalAsCcw());
            calibrator.resetOpticalCrossings();
            assertEquals(missed == 0, spin(calibrator, -1.0, missed) && calibrator.latchOpticalAsCw());
            calibrator.resetOpticalCrossings();
            assertTrue(spin(calibrator, 1.0, 0) && calibrator.latchOpticalAsCcw());
        }
    }

    @Test
    public void aTagOnTheOppositeWallIsNotAWholeTurn() {
        ImuYawScalarCalibrator calibrator = new ImuYawScalarCalibrator();
        double time = 0.0;
        for (int half = 0; half <= 24; half++) {
            for (int i = -5; i <= 5; i++) {
                double angle = Math.PI * half + Math.toRadians(2.0 * i);
                time = (angle + 1.0) / 2.0;
                calibrator.recordOpticalTxSample(time, 2.0 * i, 0.0, angle);
            }
        }
        assertEquals(12, calibrator.getResult().opticalFullRevolutions);
    }

    private static boolean spin(ImuYawScalarCalibrator calibrator, double side, int missed) {
        for (int turn = 0; turn <= 20; turn++) {
            for (int i = -5; i <= 5; i++) {
                double angle = 2.0 * Math.PI * turn + Math.toRadians(2.0 * i);
                if (missed == 0 || turn != missed) {
                    calibrator.recordOpticalTxSample((angle + 1.0) / 2.0, 2.0 * i, 0.0, side * angle);
                }
            }
        }
        return calibrator.getResult().opticalFullRevolutions >= ImuYawScalarCalibrator.MIN_REVOLUTIONS;
    }
}
