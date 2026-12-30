package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;
import org.kodikas.ftclib.calibration.CameraMountSolver;

public class CameraMountSolverTest {

    private static final double MIDDLE = 1.79285;
    private static final double DEG = Math.PI / 180.0;
    private static final double[] SIDE_M = {0.48895, 0.39370, 0.25400, 0.15875};

    private final CameraMountSolver solver = new CameraMountSolver();
    private final Random random = new Random(24032);

    @Test
    public void exactPicturesGiveTheExactMount() {
        double[] truth = {0.165, -0.020, 0.245, 41.5 * DEG, 2.5 * DEG, 0.03, -0.02, 1.01};
        seeFromBothSides(truth, 0.0, 0.0);
        CameraMountSolver.Result found = solver.solve(0.14, 0.0, 0.22, 45.0 * DEG, 0.0);
        assertTrue(found.solved);
        assertEquals(truth[0], found.forwardM, 0.001);
        assertEquals(truth[1], found.leftM, 0.001);
        assertEquals(truth[2], found.heightM, 0.001);
        assertEquals(truth[3], found.pitchRad, 0.05 * DEG);
        assertEquals(truth[4], found.yawRad, 0.05 * DEG);
        assertEquals(truth[5], found.shiftXM, 0.001);
        assertEquals(truth[6], found.shiftYM, 0.001);
        assertEquals(truth[7], found.distanceScale, 0.002);
        assertTrue(found.maxDirectionRad < 0.02 * DEG);
    }

    @Test
    public void realisticErrorsStillPlaceTheTagsWithinThreeCentimetres() {
        int bad = 0;
        double squares = 0.0;
        for (int run = 0; run < 300; run++) {
            double[] truth = {
                0.14 + spread(0.03), spread(0.02), 0.22 + spread(0.03),
                (45.0 + spread(4.0)) * DEG, spread(2.5) * DEG,
                0.012 * random.nextGaussian(), 0.012 * random.nextGaussian(),
                1.0 + 0.01 * random.nextGaussian()
            };
            seeFromBothSides(truth, 0.0014, 0.004);
            CameraMountSolver.Result found = solver.solve(0.14, 0.0, 0.22, 45.0 * DEG, 0.0);
            assertTrue(found.solved);
            assertTrue(found.rmsDirectionRad < 0.35 * DEG);
            double worst = 0.0;
            for (double ahead : new double[] {0.6, 1.0, 1.5}) {
                double error = placeError(truth, found, ahead);
                squares += error * error / 900.0;
                worst = Math.max(worst, error);
            }
            bad += worst > 0.03 ? 1 : 0;
        }
        assertTrue("typical " + Math.sqrt(squares), Math.sqrt(squares) < 0.015);
        assertTrue("bad " + bad, bad < 9);
    }

    @Test
    public void unusableSightingsAreRefused() {
        assertFalse(solver.record(0, 0, 0, 1, 0, 1, 0, 0, 0.0));
        assertFalse(solver.record(Double.NaN, 0, 0, 1, 0, 1, 0, 0, 1.0));
        assertFalse(solver.solve(0.14, 0.0, 0.22, 45.0 * DEG, 0.0).solved);
        for (int i = 0; i < 10; i++) {
            assertTrue(solver.record(0, 0, 0, 1.2, 0, 1.26, 0, 0, 1.5));
        }
        assertFalse(solver.solve(0.14, 0.0, 0.22, 45.0 * DEG, 0.0).solved);
        for (int i = 10; i < CameraMountSolver.MAX_SIGHTINGS; i++) {
            assertTrue(solver.record(0, 0, 0, 1.2, 0, 1.26, 0, 0, 1.5));
        }
        assertFalse(solver.record(0, 0, 0, 1.2, 0, 1.26, 0, 0, 1.5));
        solver.reset();
        assertEquals(0, solver.getCount());
    }

    private double spread(double limit) {
        return limit * (2.0 * random.nextDouble() - 1.0);
    }

    private void seeFromBothSides(double[] mount, double directionNoise, double placeNoise) {
        solver.reset();
        double[][] places = {{0.0, 0.65}, {-1.0, 0.36}, {1.0, 0.33}};
        for (int side = -1; side <= 1; side += 2) {
            for (double[] place : places) {
                double x = MIDDLE + side * 0.32385 + place[0];
                double y = MIDDLE + side * (MIDDLE - place[1]);
                double heading = Math.atan2(MIDDLE - y, MIDDLE + side * 0.32385 - x);
                double seenX = x + placeNoise * random.nextGaussian();
                double seenY = y + placeNoise * random.nextGaussian();
                for (double aside : SIDE_M) {
                    double tagX = MIDDLE + side * aside;
                    double tagY = MIDDLE + side * 0.33278;
                    double dx = tagX + mount[5] - x;
                    double dy = tagY + mount[6] - y;
                    double[] seen = look(
                            mount,
                            dx * Math.cos(heading) + dy * Math.sin(heading),
                            -dx * Math.sin(heading) + dy * Math.cos(heading));
                    double depth = seen[2] * mount[7];
                    assertTrue(solver.record(
                            seenX, seenY, heading, tagX, tagY, 1.26481,
                            depth * (seen[0] / seen[2] + directionNoise * random.nextGaussian()),
                            depth * (seen[1] / seen[2] + directionNoise * random.nextGaussian()),
                            depth));
                }
            }
        }
        assertEquals(24, solver.getCount());
    }

    private static double[] look(double[] mount, double forward, double left) {
        double f = forward - mount[0];
        double l = left - mount[1];
        double up = 1.26481 - mount[2];
        double ahead = f * Math.cos(mount[4]) + l * Math.sin(mount[4]);
        double aside = l * Math.cos(mount[4]) - f * Math.sin(mount[4]);
        return new double[] {
            -aside,
            ahead * Math.sin(mount[3]) - up * Math.cos(mount[3]),
            ahead * Math.cos(mount[3]) + up * Math.sin(mount[3])
        };
    }

    private static double placeError(
            double[] truth, CameraMountSolver.Result found, double ahead) {
        double[] seen = look(truth, ahead, 0.1);
        double level = seen[2] * Math.cos(found.pitchRad) + seen[1] * Math.sin(found.pitchRad);
        double forward = found.forwardM
                + level * Math.cos(found.yawRad) + seen[0] * Math.sin(found.yawRad);
        double left = found.leftM
                + level * Math.sin(found.yawRad) - seen[0] * Math.cos(found.yawRad);
        return Math.hypot(forward - ahead, left - 0.1);
    }
}
