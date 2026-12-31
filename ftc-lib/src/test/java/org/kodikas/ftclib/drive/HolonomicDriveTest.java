package org.kodikas.ftclib.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import org.junit.Test;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.PursuitFollower;

/**
 * The expected wheel speeds come from the place and direction of every wheel, not from the formulas of the
 * drive: a wheel must roll as fast as the floor passes below it along its own driving direction.
 */
public class HolonomicDriveTest {
    private static final double WHEEL_SPEED = 1.8;
    private static final double LONG = 0.17;
    private static final double WIDE = 0.20;
    private static final double AHEAD = -0.06;

    /** Where a wheel sits, and which floor movement turns it by one meter: rolling direction and roller angle. */
    private static final class Wheel {
        final double x;
        final double y;
        final double alongX;
        final double alongY;

        Wheel(double x, double y, double alongX, double alongY) {
            this.x = x;
            this.y = y;
            this.alongX = alongX;
            this.alongY = alongY;
        }

        double speed(double vx, double vy, double omega) {
            return (vx - omega * y) * alongX + (vy + omega * x) * alongY;
        }
    }

    private static final double D = Math.sqrt(0.5);
    private static final Wheel[] MECANUM = {
        new Wheel(LONG, WIDE, 1, -1), new Wheel(LONG, -WIDE, 1, 1),
        new Wheel(-LONG, WIDE, 1, 1), new Wheel(-LONG, -WIDE, 1, -1)};
    private static final Wheel[] X = {
        new Wheel(LONG, LONG, D, -D), new Wheel(LONG, -LONG, D, D),
        new Wheel(-LONG, LONG, D, D), new Wheel(-LONG, -LONG, D, -D)};
    private static final Wheel[] H = {
        new Wheel(0, WIDE, 1, 0), new Wheel(0, -WIDE, 1, 0), new Wheel(AHEAD, 0, 0, 1)};
    private static final Wheel[] H5 = {
        new Wheel(LONG, WIDE, 1, 0), new Wheel(LONG, -WIDE, 1, 0),
        new Wheel(-LONG, WIDE, 1, 0), new Wheel(-LONG, -WIDE, 1, 0), new Wheel(AHEAD, 0, 0, 1)};

    private static CachedMotor[] motors(int count) {
        CachedMotor[] m = new CachedMotor[count];
        for (int i = 0; i < count; i++) {
            m[i] = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        }
        return m;
    }

    @Test
    public void theBatteryCorrectionKeepsTheDirection() {
        for (Wheel[] wheels : new Wheel[][] {MECANUM, X, H, H5}) {
            for (double volts : new double[] {10.2, 10.8, 11.0, 11.6, 13.5}) {
                PowerBudgeter budgeter = new PowerBudgeter();
                budgeter.setDrivetrainVoltageNormalizationEnabled(true);
                CachedMotor[] m = new CachedMotor[wheels.length];
                for (int i = 0; i < m.length; i++) {
                    m[i] = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
                }
                HolonomicDrive drive = drive(wheels, m);
                drive.setSpeeds(new ChassisSpeeds(1.6, 0.5, 0.9));
                for (int loop = 0; loop < 200; loop++) {
                    budgeter.update(volts);
                    drive.compute(0.02);
                    drive.writeActuators();
                }
                double ratio = m[0].getLastAppliedPower() / m[0].getTargetPower();
                for (int i = 0; i < m.length; i++) {
                    assertEquals("wheel " + i + " at " + volts + " V",
                            m[i].getTargetPower() * ratio, m[i].getLastAppliedPower(), 1.0e-6);
                }
            }
        }
    }

    /** Builds a drive with the top speeds this geometry really has when its wheels reach WHEEL_SPEED. */
    private static HolonomicDrive drive(Wheel[] wheels, CachedMotor[] m) {
        if (wheels == MECANUM) {
            return HolonomicDrive.mecanum(3, WHEEL_SPEED, WHEEL_SPEED, WHEEL_SPEED / (LONG + WIDE),
                    m[0], m[1], m[2], m[3]);
        }
        if (wheels == X) {
            return HolonomicDrive.xDrive(3, WHEEL_SPEED / D, WHEEL_SPEED / D, WHEEL_SPEED / (LONG / D),
                    m[0], m[1], m[2], m[3]);
        }
        if (wheels == H) {
            return HolonomicDrive.hDrive(3, WHEEL_SPEED, WHEEL_SPEED, WHEEL_SPEED / WIDE, AHEAD, m[0], m[1], m[2]);
        }
        return HolonomicDrive.hDrive(3, WHEEL_SPEED, WHEEL_SPEED, WHEEL_SPEED / WIDE, AHEAD,
                m[0], m[1], m[2], m[3], m[4]);
    }

    private static final Wheel[][] ALL = {MECANUM, X, H, H5};

    @Test
    public void everyWheelRollsAsFastAsTheFloorBelowIt() {
        double[][] wishes = {{0.6, 0, 0}, {0, 0.6, 0}, {0, 0, 1.5}, {-0.4, 0.3, -1.0}, {0.3, -0.5, 0.8}};
        for (Wheel[] wheels : ALL) {
            CachedMotor[] m = motors(wheels.length);
            HolonomicDrive drive = drive(wheels, m);
            for (double[] v : wishes) {
                drive.setSpeeds(ChassisSpeeds.of(v[0], v[1], v[2]));
                drive.compute(0.02);
                drive.writeActuators();
                for (int i = 0; i < wheels.length; i++) {
                    assertEquals(wheels[i].speed(v[0], v[1], v[2]) / WHEEL_SPEED, m[i].getLastAppliedPower(), 1e-9);
                }
            }
        }
    }

    @Test
    public void tooFastAWishKeepsItsDirection() {
        for (Wheel[] wheels : ALL) {
            CachedMotor[] m = motors(wheels.length);
            HolonomicDrive drive = drive(wheels, m);
            drive.setSpeeds(ChassisSpeeds.of(3.0, 2.0, 5.0));
            drive.compute(0.02);
            double largest = 0.0;
            for (Wheel wheel : wheels) {
                largest = Math.max(largest, Math.abs(wheel.speed(3.0, 2.0, 5.0)));
            }
            assertTrue(largest > WHEEL_SPEED);
            for (int i = 0; i < wheels.length; i++) {
                assertEquals(wheels[i].speed(3.0, 2.0, 5.0) / largest, m[i].getTargetPower(), 1e-9);
            }
        }
    }

    @Test
    public void aSlowerSidewaysSpeedNeedsMorePower() {
        CachedMotor[] m = motors(4);
        HolonomicDrive drive = HolonomicDrive.mecanum(1, 1.6, 1.2, 4.0, m[0], m[1], m[2], m[3]);
        drive.setSpeeds(ChassisSpeeds.of(0.0, 0.6, 0.0));
        drive.compute(0.02);
        assertEquals(-0.5, m[0].getTargetPower(), 1e-12);
        assertEquals(0.5, m[1].getTargetPower(), 1e-12);
    }

    @Test
    public void aBrokenNumberStopsEveryWheel() {
        double[] broken = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : broken) {
            for (int part = 0; part < 3; part++) {
                CachedMotor[] m = motors(4);
                HolonomicDrive drive = drive(MECANUM, m);
                drive.setSpeeds(ChassisSpeeds.of(0.5, 0.5, 0.5));
                drive.compute(0.02);
                drive.setSpeeds(ChassisSpeeds.of(part == 0 ? bad : 0.5, part == 1 ? bad : 0.5, part == 2 ? bad : 0.5));
                drive.compute(0.02);
                for (CachedMotor motor : m) {
                    assertEquals(0.0, motor.getTargetPower(), 0.0);
                }
            }
        }
    }

    @Test
    public void theWishIsCopiedAndStopForgetsIt() {
        CachedMotor[] m = motors(4);
        HolonomicDrive drive = drive(X, m);
        ChassisSpeeds wish = ChassisSpeeds.of(0.5, 0.0, 0.0);
        drive.setSpeeds(wish);
        wish.clear();
        drive.compute(0.02);
        drive.writeActuators();
        assertTrue(m[0].getLastAppliedPower() > 0.1);
        drive.stop();
        for (CachedMotor motor : m) {
            assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
        }
        drive.compute(0.02);
        drive.writeActuators();
        assertEquals(0.0, m[0].getLastAppliedPower(), 0.0);
        assertEquals(1 << 3, drive.requirementMask());
    }

    @Test
    public void mistakesInTheSetupAreNamed() {
        CachedMotor[] m = motors(5);
        for (double bad : new double[] {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.MIN_VALUE}) {
            assertThrows(IllegalArgumentException.class,
                    () -> HolonomicDrive.mecanum(1, bad, 1, 1, m[0], m[1], m[2], m[3]));
            assertThrows(IllegalArgumentException.class,
                    () -> HolonomicDrive.xDrive(1, 1, bad, 1, m[0], m[1], m[2], m[3]));
            assertThrows(IllegalArgumentException.class,
                    () -> HolonomicDrive.hDrive(1, 1, 1, bad, 0, m[0], m[1], m[2]));
        }
        assertThrows(IllegalArgumentException.class,
                () -> HolonomicDrive.hDrive(1, 1, 1, 1, Double.NaN, m[0], m[1], m[2], m[3], m[4]));
        assertThrows(IllegalArgumentException.class,
                () -> HolonomicDrive.mecanum(16, 1, 1, 1, m[0], m[1], m[2], m[3]));
        assertThrows(IllegalArgumentException.class,
                () -> HolonomicDrive.mecanum(1, 1, 1, 1, m[0], null, m[2], m[3]));
        assertThrows(IllegalArgumentException.class,
                () -> HolonomicDrive.mecanum(1, 1, 1, 1, m[0], m[1], m[2], m[0]));
    }

    @Test
    public void everyDriveFollowsAPathToItsEnd() {
        for (Wheel[] wheels : ALL) {
            for (double heading : new double[] {0.0, Math.PI / 2, Math.PI}) {
                CachedMotor[] m = motors(wheels.length);
                HolonomicDrive drive = drive(wheels, m);
                Pose2d pose = Pose2d.of(0.3, 0.6, heading);
                KodiPathChain path = KodiPathChain.builder(pose)
                        .hermiteQuinticTo(Vec2d.of(1.5, 1.2), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                        .withConstantHeading(heading)
                        .build();
                PursuitFollower follower = new PursuitFollower();
                follower.start(path);
                ChassisSpeeds wish = new ChassisSpeeds();
                ChassisSpeeds moving = new ChassisSpeeds();
                ChassisSpeeds onField = new ChassisSpeeds();
                double time = 0.0;
                while (!follower.isFinished()) {
                    follower.update(pose, moving, 0.01, wish);
                    drive.setSpeeds(wish);
                    drive.compute(0.01);
                    drive.writeActuators();
                    robotSpeed(wheels, m, moving);
                    moving.robotToFieldInto(pose.heading, onField);
                    pose.set(pose.x + 0.01 * onField.vx, pose.y + 0.01 * onField.vy, pose.heading + 0.01 * onField.omega);
                    time += 0.01;
                    assertTrue("the path did not end", time < 10.0);
                }
                assertEquals(1.5, pose.x, 0.04);
                assertEquals(1.2, pose.y, 0.04);
                assertEquals(0.0, MathUtil.angleDiffRad(heading, pose.heading), 0.05);
            }
        }
    }

    @Test
    public void aMecanumPathCanBeDrivenBackwards() {
        Pose2d pose = Pose2d.of(0.3, 0.6, Math.PI);
        KodiPathChain path = KodiPathChain.builder(pose)
                .hermiteQuinticTo(Vec2d.of(1.5, 1.6), Vec2d.of(1.8, 0.0), Vec2d.of(0.0, 1.8))
                .withBackwardsHeading()
                .build();
        for (KodiPathChain way : new KodiPathChain[] {path, path.mirrorForAlliance(KodiPathChain.Alliance.BLUE,
                KodiPathChain.FieldSymmetry.ROTATIONAL_180, 3.6)}) {
            pose.copyFrom(way.getStartPose());
            PursuitFollower follower = new PursuitFollower();
            follower.start(way);
            ChassisSpeeds wish = new ChassisSpeeds();
            ChassisSpeeds moving = new ChassisSpeeds();
            ChassisSpeeds onField = new ChassisSpeeds();
            for (double time = 0.0; !follower.isFinished(); time += 0.01) {
                assertTrue("the path did not end", time < 10.0);
                follower.update(pose, moving, 0.01, wish);
                moving.copyFrom(wish);
                moving.robotToFieldInto(pose.heading, onField);
                pose.set(pose.x + 0.01 * onField.vx, pose.y + 0.01 * onField.vy, pose.heading + 0.01 * onField.omega);
                if (time > 0.3 && time < 0.8) {
                    assertTrue("forward " + wish.vx, wish.vx < -0.3);
                }
            }
            boolean mirrored = way != path;
            assertEquals(mirrored ? 2.1 : 1.5, pose.x, 0.04);
            assertEquals(mirrored ? 2.0 : 1.6, pose.y, 0.04);
            assertEquals(0.0, MathUtil.angleDiffRad(mirrored ? Math.PI / 2 : -Math.PI / 2, pose.heading), 0.05);
        }
    }

    /** Finds the robot movement that fits the wheel powers best (least squares, solved with Cramer's rule). */
    private static void robotSpeed(Wheel[] wheels, CachedMotor[] m, ChassisSpeeds out) {
        double[][] a = new double[3][3];
        double[] b = new double[3];
        for (int i = 0; i < wheels.length; i++) {
            double[] row = {wheels[i].speed(1, 0, 0), wheels[i].speed(0, 1, 0), wheels[i].speed(0, 0, 1)};
            for (int r = 0; r < 3; r++) {
                b[r] += row[r] * m[i].getLastAppliedPower() * WHEEL_SPEED;
                for (int c = 0; c < 3; c++) {
                    a[r][c] += row[r] * row[c];
                }
            }
        }
        double[] v = new double[3];
        double whole = determinant(a);
        for (int c = 0; c < 3; c++) {
            double[][] swapped = {a[0].clone(), a[1].clone(), a[2].clone()};
            for (int r = 0; r < 3; r++) {
                swapped[r][c] = b[r];
            }
            v[c] = determinant(swapped) / whole;
        }
        out.set(v[0], v[1], v[2]);
    }

    private static double determinant(double[][] a) {
        return a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1])
                - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0])
                + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]);
    }

    @Test
    public void theLoopCreatesNoGarbage() throws Exception {
        HolonomicDrive drive = drive(H5, motors(5));
        ChassisSpeeds wish = new ChassisSpeeds();
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        Object id = Thread.currentThread().getId();
        long smallest = Long.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long before = (Long) allocated.invoke(bean, id);
            for (int i = 0; i < 20_000; i++) {
                wish.set(0.001 * (i % 900), 0.2, -0.3);
                drive.setSpeeds(wish);
                drive.compute(0.01);
                drive.writeActuators();
            }
            smallest = Math.min(smallest, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue("allocated " + smallest + " bytes", smallest < 1_000);
    }
}
