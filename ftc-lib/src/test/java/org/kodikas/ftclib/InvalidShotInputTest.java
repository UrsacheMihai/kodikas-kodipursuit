package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.ballistics.ShotSolution;
import org.kodikas.ftclib.ballistics.SotmSolver;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

public class InvalidShotInputTest {
    private static final double[] INVALID = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
    private final BallisticProfile profile = new BallisticProfile(new double[] {1, 2, 3},
            new double[] {0.1, 0.4, 0.8}, new double[] {0.2, 0.4, 0.6}, new double[] {0.7, 0.8, 0.9});
    private final SotmSolver solver = new SotmSolver(profile, 0, 0);
    private final ShotSolution out = new ShotSolution();

    private void solve(double[] input, double yaw) throws IllegalAccessException {
        solver.solve(new Pose2d(input[0], input[1], input[2]), new ChassisSpeeds(),
                new Vec2d(input[3], input[4]), 1, false, false, true, yaw, 0.02, out);
        for (Field field : ShotSolution.class.getFields()) {
            if (field.getType() == double.class) {
                assertTrue(field.getName(), Double.isFinite(field.getDouble(out)));
            }
        }
    }

    @Test
    public void invalidGeometryClearsLockAndRecoversWithFreshEnterTolerance() throws Exception {
        solver.setCenterPwm(0.47);
        solver.setSchmittTolerancesDeg(1, 3);
        double[] valid = {0, 0, 0, 2, 0};
        for (int i = 0; i < valid.length; i++) {
            for (double bad : INVALID) {
                solve(valid, 0);
                assertTrue(out.isReadyToFire);
                double[] invalid = valid.clone();
                invalid[i] = bad;
                solve(invalid, 0);
                assertTrue(out.stowed);
                assertFalse(out.isReadyToFire);
                assertFalse(out.inSoftStopAssistZone);
                assertEquals(0.47, out.turretServoNormalized, 1e-10);
                assertEquals(0, out.flywheelPower, 0);
                assertEquals(0, out.headingAssistOmegaRadPerSec, 0);
                solve(valid, Math.toRadians(2));
                assertFalse(out.isReadyToFire);
                solve(valid, 0);
                assertFalse(out.stowed);
                assertTrue(out.isReadyToFire);
                assertEquals(0.8, out.flywheelPower, 1e-10);
            }
        }
    }

    @Test
    public void invalidMeasuredYawStaysFinite() throws Exception {
        for (double bad : INVALID) {
            solve(new double[] {0, 0, 0, 2, 0}, bad);
            assertEquals(Double.isNaN(bad), out.isReadyToFire);
        }
    }

    @Test
    public void overflowingDisplacementStows() throws Exception {
        solve(new double[] {-Double.MAX_VALUE, 0, 0, Double.MAX_VALUE, 0}, 0);
        assertTrue(out.stowed);
        assertFalse(out.isReadyToFire);
        assertEquals(0, out.flywheelPower, 0);
    }

    @Test
    public void nonfiniteProfileQueriesAreBounded() {
        for (double bad : INVALID) {
            double tof = profile.evaluateTimeOfFlight(bad);
            assertTrue(Double.isFinite(tof) && tof > 0);
            double hood = profile.evaluateHoodPitch(bad);
            assertTrue(hood >= 0 && hood <= 1);
            double power = profile.evaluateScoringPower(bad);
            assertTrue(power >= 0 && power <= 1);
        }
    }
}
