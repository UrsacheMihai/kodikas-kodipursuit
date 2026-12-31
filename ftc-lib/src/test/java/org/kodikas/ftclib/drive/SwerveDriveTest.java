package org.kodikas.ftclib.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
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
 * Drives simulated wheels that need time to turn. Where the robot goes comes from the place and the real
 * direction of every wheel, never from the numbers inside the drive.
 */
public class SwerveDriveTest {
    private static final double TOP = 1.8;
    private static final double GAIN = 1.2;
    private static final double[][] SQUARE = {{0.16, 0.16}, {0.16, -0.16}, {-0.16, 0.16}, {-0.16, -0.16}};
    private static final double[][] LONG = {{0.20, 0.13}, {0.20, -0.13}, {-0.10, 0.13}, {-0.10, -0.13}};
    private static final double[][] THREE = {{0.18, 0.0}, {-0.10, 0.15}, {-0.10, -0.15}};
    private static final double[][] TWO = {{0.15, 0.15}, {-0.15, -0.15}};
    private static final double[][][] ALL = {SQUARE, LONG, THREE, TWO};

    /** A steering that turns at most 9 rad/s and reaches a new speed with a delay. */
    private static final class Wheel implements SwerveSteering {
        double angle;
        double rate;
        double power;
        double speed;
        double noise;
        double turned;
        boolean broken;
        boolean refuses;

        @Override
        public double readAngleRad() {
            // Whole turns must not matter.
            return broken ? Double.NaN : angle + noise + 4.0 * Math.PI;
        }

        @Override
        public void setPower(double power) {
            if (refuses) {
                throw new IllegalStateException("steering");
            }
            this.power = power;
        }

        void step(double dt, double rollPower) {
            rate += (9.0 * power - rate) * (1.0 - Math.exp(-dt / 0.04));
            angle += rate * dt;
            turned += Math.abs(rate * dt);
            speed += (rollPower * TOP - speed) * (1.0 - Math.exp(-dt / 0.08));
        }
    }

    private static final class Rig {
        final double[][] places;
        final Wheel[] wheels;
        final CachedMotor[] motors;
        final SwerveDrive drive;

        Rig(double[][] places, PowerBudgeter budgeter) {
            this.places = places;
            wheels = new Wheel[places.length];
            motors = new CachedMotor[places.length];
            SwerveModule[] modules = new SwerveModule[places.length];
            for (int i = 0; i < places.length; i++) {
                wheels[i] = new Wheel();
                motors[i] = motor(budgeter);
                modules[i] = new SwerveModule(places[i][0], places[i][1], motors[i], wheels[i], GAIN, 0.0);
            }
            drive = new SwerveDrive(3, TOP, modules);
        }

        void loop(double dt) {
            drive.readSensors(dt);
            drive.compute(dt);
            drive.writeActuators();
            for (int i = 0; i < wheels.length; i++) {
                wheels[i].step(dt, motors[i].getLastAppliedPower());
            }
        }

        /** The movement that fits all rolling wheels best: the mean push, and the turning around the middle. */
        void moves(ChassisSpeeds out) {
            double x = 0;
            double y = 0;
            double mx = 0;
            double my = 0;
            int n = wheels.length;
            for (int i = 0; i < n; i++) {
                x += places[i][0] / n;
                y += places[i][1] / n;
                mx += wheels[i].speed * Math.cos(wheels[i].angle) / n;
                my += wheels[i].speed * Math.sin(wheels[i].angle) / n;
            }
            double turn = 0;
            double size = 0;
            for (int i = 0; i < n; i++) {
                double px = places[i][0] - x;
                double py = places[i][1] - y;
                turn += px * wheels[i].speed * Math.sin(wheels[i].angle) - py * wheels[i].speed * Math.cos(wheels[i].angle);
                size += px * px + py * py;
            }
            double w = turn / size;
            out.set(mx + w * y, my - w * x, w);
        }
    }

    private static CachedMotor motor(PowerBudgeter budgeter) {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
    }

    private static void settle(Rig rig, double vx, double vy, double omega) {
        rig.drive.setSpeeds(ChassisSpeeds.of(vx, vy, omega));
        for (int i = 0; i < 200; i++) {
            rig.loop(0.02);
        }
    }

    @Test
    public void theRobotMovesAsAsked() {
        double[][] wishes = {{0.6, 0, 0}, {0, 0.6, 0}, {0, 0, 3.0}, {-0.5, 0.4, -1.5}, {0.3, -0.7, 2.0}, {-0.9, 0, 0}};
        for (double[][] places : ALL) {
            Rig rig = new Rig(places, null);
            for (double[] v : wishes) {
                settle(rig, v[0], v[1], v[2]);
                ChassisSpeeds is = new ChassisSpeeds();
                rig.moves(is);
                assertEquals(v[0], is.vx, 0.01);
                assertEquals(v[1], is.vy, 0.01);
                assertEquals(v[2], is.omega, 0.04);
                for (int i = 0; i < places.length; i++) {
                    // Every wheel has to roll exactly as the floor passes below it, or it would scrub.
                    double x = v[0] - v[2] * places[i][1];
                    double y = v[1] + v[2] * places[i][0];
                    Wheel w = rig.wheels[i];
                    assertEquals(x, w.speed * Math.cos(w.angle), 0.02);
                    assertEquals(y, w.speed * Math.sin(w.angle), 0.02);
                }
            }
        }
    }

    @Test
    public void tooFastAWishKeepsItsDirection() {
        Rig rig = new Rig(LONG, null);
        settle(rig, 3.0, 2.0, 5.0);
        ChassisSpeeds is = new ChassisSpeeds();
        rig.moves(is);
        double part = is.vx / 3.0;
        assertTrue("part " + part, part > 0.3 && part < 0.6);
        assertEquals(2.0 * part, is.vy, 0.02);
        assertEquals(5.0 * part, is.omega, 0.06);
        double fastest = 0.0;
        for (CachedMotor motor : rig.motors) {
            fastest = Math.max(fastest, Math.abs(motor.getLastAppliedPower()));
        }
        assertEquals(1.0, fastest, 1e-3);
    }

    @Test
    public void aWheelTurnsAtMostAQuarterAndRollsBackwardsInstead() {
        Rig rig = new Rig(SQUARE, null);
        settle(rig, 0.8, 0.0, 0.0);
        rig.wheels[0].turned = 0.0;
        settle(rig, -0.8, 0.0, 0.0);
        assertEquals(0.0, rig.wheels[0].turned, 1e-6);
        assertTrue(rig.motors[0].getLastAppliedPower() < -0.4);
        for (int degrees = 0; degrees < 360; degrees += 7) {
            Rig other = new Rig(SQUARE, null);
            for (Wheel wheel : other.wheels) {
                wheel.angle = Math.toRadians(degrees);
            }
            settle(other, 0.8, 0.0, 0.0);
            assertTrue(degrees + " turned " + other.wheels[1].turned, other.wheels[1].turned < Math.toRadians(100));
            ChassisSpeeds is = new ChassisSpeeds();
            other.moves(is);
            assertEquals(0.8, is.vx, 0.01);
            assertEquals(0.0, is.vy, 0.02);
        }
    }

    @Test
    public void aWheelThatPointsTheWrongWayPushesLess() {
        for (int degrees : new int[] {0, 30, 60, 90}) {
            Rig rig = new Rig(SQUARE, null);
            rig.wheels[2].angle = Math.toRadians(degrees);
            rig.drive.setSpeeds(ChassisSpeeds.of(0.9, 0.0, 0.0));
            rig.drive.readSensors(0.02);
            rig.drive.compute(0.02);
            assertEquals(0.5, rig.motors[0].getTargetPower(), 1e-9);
            assertEquals(0.5 * Math.cos(Math.toRadians(degrees)), rig.motors[2].getTargetPower(), 1e-9);
        }
    }

    @Test
    public void aShakingSensorNearAQuarterTurnDoesNotMakeTheWheelHesitate() {
        Rig rig = new Rig(SQUARE, null);
        for (Wheel wheel : rig.wheels) {
            wheel.angle = Math.PI / 2;
        }
        rig.drive.setSpeeds(ChassisSpeeds.of(0.8, 0.0, 0.0));
        double sign = 0.0;
        for (int i = 0; i < 100; i++) {
            for (Wheel wheel : rig.wheels) {
                wheel.noise = Math.toRadians(i % 2 == 0 ? 2.0 : -2.0);
            }
            rig.loop(0.01);
            if (i < 10) {
                double now = Math.signum(rig.wheels[0].power);
                assertTrue("changed its mind in loop " + i, sign == 0.0 || now == sign);
                sign = now;
            }
        }
        assertTrue(Math.abs(Math.sin(rig.wheels[0].angle)) < 0.1);
    }

    @Test
    public void standingStillKeepsTheWheelsWhereTheyPoint() {
        Rig rig = new Rig(SQUARE, null);
        rig.wheels[0].angle = 0.7;
        settle(rig, 0.0, 0.0, 0.0);
        assertEquals("nothing may move before the first wish", 0.7, rig.wheels[0].angle, 0.0);
        settle(rig, 0.0, 0.5, 0.0);
        double before = rig.wheels[0].angle;
        settle(rig, 0.0, 0.0, 0.0);
        assertEquals(before, rig.wheels[0].angle, 1e-3);
        settle(rig, 0.001, 0.0, 0.0);
        assertEquals("a tiny correction may not turn the wheels", before, rig.wheels[0].angle, 1e-3);
        assertEquals(0.0, rig.motors[0].getLastAppliedPower(), 0.0);
        rig.wheels[0].angle += 0.5;
        settle(rig, 0.0, 0.0, 0.0);
        assertEquals("a pushed wheel turns back", before, rig.wheels[0].angle, 0.02);
    }

    @Test
    public void theBatteryCorrectionKeepsTheDirection() {
        for (double volts : new double[] {10.2, 10.8, 11.6, 13.5}) {
            PowerBudgeter budgeter = new PowerBudgeter();
            budgeter.setDrivetrainVoltageNormalizationEnabled(true);
            Rig rig = new Rig(LONG, budgeter);
            rig.drive.setSpeeds(ChassisSpeeds.of(1.5, 0.5, 1.2));
            for (int i = 0; i < 300; i++) {
                budgeter.update(volts);
                rig.loop(0.02);
            }
            ChassisSpeeds is = new ChassisSpeeds();
            rig.moves(is);
            assertEquals(volts + " V", 0.5 / 1.5, is.vy / is.vx, 0.01);
            assertEquals(volts + " V", 1.2 / 1.5, is.omega / is.vx, 0.03);
        }
    }

    @Test
    public void aBrokenNumberStopsTheRobot() {
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            for (int part = 0; part < 3; part++) {
                Rig rig = new Rig(SQUARE, null);
                settle(rig, 0.5, 0.5, 0.5);
                rig.drive.setSpeeds(ChassisSpeeds.of(part == 0 ? bad : 0.5, part == 1 ? bad : 0.5, part == 2 ? bad : 0.5));
                rig.loop(0.02);
                for (CachedMotor motor : rig.motors) {
                    assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
                }
            }
        }
        // Finite numbers that overflow on the way may not reach a motor either.
        Rig rig = new Rig(SQUARE, null);
        rig.drive.setSpeeds(ChassisSpeeds.of(1e308, 0.0, -1e308));
        rig.loop(0.02);
        for (int i = 0; i < 4; i++) {
            assertTrue(Math.abs(rig.motors[i].getLastAppliedPower()) <= 1.0);
            assertTrue(Math.abs(rig.wheels[i].power) <= 1.0);
        }
    }

    @Test
    public void aBrokenSensorSwitchesOffOnlyItsWheel() {
        Rig rig = new Rig(SQUARE, null);
        settle(rig, 0.8, 0.0, 0.0);
        rig.wheels[1].broken = true;
        rig.drive.setSpeeds(ChassisSpeeds.of(0.0, 0.8, 0.0));
        rig.loop(0.02);
        assertTrue(Double.isNaN(new SwerveModule(0, 0, motor(null), rig.wheels[1], 1, 0).getAngleRad()));
        for (int i = 0; i < 100; i++) {
            rig.loop(0.02);
            assertEquals(0.0, rig.motors[1].getLastAppliedPower(), 0.0);
            assertEquals(0.0, rig.wheels[1].power, 0.0);
        }
        assertTrue(Math.abs(rig.motors[0].getLastAppliedPower()) > 0.4);
        rig.wheels[1].broken = false;
        settle(rig, 0.0, 0.8, 0.0);
        assertTrue("it works again", Math.abs(rig.motors[1].getLastAppliedPower()) > 0.4);
    }

    @Test
    public void nothingMovesBeforeTheSensorsWereRead() {
        Rig rig = new Rig(SQUARE, null);
        rig.drive.setSpeeds(ChassisSpeeds.of(1.0, 0.0, 0.0));
        rig.drive.compute(0.02);
        rig.drive.writeActuators();
        assertEquals(0.0, rig.motors[0].getLastAppliedPower(), 0.0);
        assertEquals(0.0, rig.wheels[0].power, 0.0);
    }

    @Test
    public void theFrictionPowerHelpsInBothDirections() {
        for (double side : new double[] {1.0, -1.0}) {
            Wheel wheel = new Wheel();
            SwerveModule front = new SwerveModule(0.1, 0.0, motor(null), wheel, 0.5, 0.1);
            SwerveModule back = new SwerveModule(-0.1, 0.0, motor(null), new Wheel(), 0.5, 0.0);
            SwerveDrive drive = new SwerveDrive(0, TOP, front, back);
            drive.setSpeeds(ChassisSpeeds.of(1.0, side * 0.2, 0.0));
            drive.readSensors(0.02);
            drive.compute(0.02);
            drive.writeActuators();
            assertEquals(side * (0.5 * Math.atan2(0.2, 1.0) + 0.1), wheel.power, 1e-9);
            assertEquals(0.0, front.getAngleRad() - 4.0 * Math.PI, 1e-9);
        }
    }

    @Test
    public void stopReachesEveryWheelEvenIfOneFails() {
        double[] sent = new double[3];
        CachedMotor[] m = new CachedMotor[3];
        Wheel[] w = {new Wheel(), new Wheel(), new Wheel()};
        SwerveModule[] modules = new SwerveModule[3];
        boolean[] refuses = new boolean[1];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            DcMotorEx raw = (DcMotorEx) Proxy.newProxyInstance(DcMotorEx.class.getClassLoader(),
                    new Class<?>[] {DcMotorEx.class}, (proxy, method, args) -> {
                        if (method.getName().equals("setPower")) {
                            if (k == 0 && refuses[0]) {
                                throw new IllegalStateException("motor");
                            }
                            sent[k] = (Double) args[0];
                        }
                        return null;
                    });
            m[i] = new CachedMotor(raw, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
            modules[i] = new SwerveModule(THREE[i][0], THREE[i][1], m[i], w[i], GAIN, 0.0);
        }
        SwerveDrive drive = new SwerveDrive(1, TOP, modules);
        drive.setSpeeds(ChassisSpeeds.of(0.5, 0.5, 0.0));
        drive.readSensors(0.02);
        drive.compute(0.02);
        drive.writeActuators();
        assertTrue(sent[1] > 0.0 && w[2].power > 0.0);
        refuses[0] = true;
        w[1].refuses = true;
        RuntimeException failure = assertThrows(IllegalStateException.class, drive::stop);
        assertEquals("motor", failure.getMessage());
        assertNotNull(failure.getSuppressed()[0]);
        assertEquals(0.0, sent[1], 0.0);
        assertEquals(0.0, sent[2], 0.0);
        assertEquals(0.0, w[0].power, 0.0);
        assertEquals(0.0, w[2].power, 0.0);

        refuses[0] = false;
        w[1].refuses = false;
        drive.stop();
        w[0].angle = 1.0;
        drive.readSensors(0.02);
        drive.compute(0.02);
        drive.writeActuators();
        for (int i = 0; i < 3; i++) {
            assertEquals(0.0, sent[i], 0.0);
            assertEquals("the old wish is forgotten", 0.0, w[i].power, 0.0);
        }
        assertEquals(1 << 1, drive.requirementMask());
    }

    @Test
    public void theWishIsCopied() {
        Rig rig = new Rig(SQUARE, null);
        ChassisSpeeds wish = ChassisSpeeds.of(0.9, 0.0, 0.0);
        rig.drive.setSpeeds(wish);
        wish.clear();
        rig.loop(0.02);
        assertEquals(0.5, rig.motors[0].getLastAppliedPower(), 1e-9);
        rig.drive.getSpeedsInto(wish);
        assertEquals(0.9, wish.vx, 0.0);
    }

    @Test
    public void mistakesInTheSetupAreNamed() {
        CachedMotor m = motor(null);
        Wheel w = new Wheel();
        SwerveModule a = new SwerveModule(0.1, 0.1, m, w, 1, 0);
        SwerveModule b = new SwerveModule(-0.1, 0.1, motor(null), new Wheel(), 1, 0);
        for (double bad : new double[] {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new SwerveDrive(1, bad, a, b));
            assertThrows(IllegalArgumentException.class, () -> new SwerveModule(0, 0, m, w, bad, 0));
        }
        for (double bad : new double[] {-0.1, 0.6, Double.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> new SwerveModule(0, 0, m, w, 1, bad));
        }
        assertThrows(IllegalArgumentException.class, () -> new SwerveModule(Double.NaN, 0, m, w, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SwerveModule(0, Double.POSITIVE_INFINITY, m, w, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SwerveModule(0, 0, null, w, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SwerveModule(0, 0, m, null, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SwerveDrive(1, 1));
        assertThrows(IllegalArgumentException.class, () -> new SwerveDrive(1, 1, a));
        assertThrows(IllegalArgumentException.class, () -> new SwerveDrive(1, 1, a, null));
        assertThrows(IllegalArgumentException.class, () -> new SwerveDrive(16, 1, a, b));
        assertThrows("same motor", IllegalArgumentException.class,
                () -> new SwerveDrive(1, 1, a, new SwerveModule(-0.1, 0, m, new Wheel(), 1, 0)));
        assertThrows("same steering", IllegalArgumentException.class,
                () -> new SwerveDrive(1, 1, a, new SwerveModule(-0.1, 0, motor(null), w, 1, 0)));
        assertThrows("same place", IllegalArgumentException.class,
                () -> new SwerveDrive(1, 1, a, new SwerveModule(0.1, 0.1, motor(null), new Wheel(), 1, 0)));
    }

    @Test
    public void itFollowsPathsWhereverTheWheelsPointAtTheStart() {
        double worst = 0.0;
        for (double[][] places : ALL) {
            for (double heading : new double[] {0.0, Math.PI / 2, Math.PI}) {
                for (int turning = 0; turning < 2; turning++) {
                    Rig rig = new Rig(places, null);
                    for (int i = 0; i < rig.wheels.length; i++) {
                        rig.wheels[i].angle = 2.1 * i + heading;
                    }
                    double end = turning == 0 ? heading : heading + 1.5;
                    Pose2d pose = Pose2d.of(0.3, 0.6, heading);
                    KodiPathChain.Builder builder = KodiPathChain.builder(pose)
                            .hermiteQuinticTo(Vec2d.of(1.5, 1.6), Vec2d.of(1.8, 0.0), Vec2d.of(0.0, 1.8));
                    KodiPathChain path = (turning == 0 ? builder.withConstantHeading(heading)
                            : builder.withLinearHeading(heading, end)).build();
                    PursuitFollower follower = new PursuitFollower();
                    follower.start(path);
                    ChassisSpeeds wish = new ChassisSpeeds();
                    ChassisSpeeds moving = new ChassisSpeeds();
                    ChassisSpeeds onField = new ChassisSpeeds();
                    for (double time = 0.0; !follower.isFinished(); time += 0.01) {
                        assertTrue("the path did not end", time < 6.0);
                        follower.update(pose, moving, 0.01, wish);
                        rig.drive.setSpeeds(wish);
                        rig.loop(0.01);
                        rig.moves(moving);
                        moving.robotToFieldInto(pose.heading, onField);
                        pose.set(pose.x + 0.01 * onField.vx, pose.y + 0.01 * onField.vy,
                                pose.heading + 0.01 * onField.omega);
                    }
                    double off = Math.hypot(pose.x - 1.5, pose.y - 1.6);
                    worst = Math.max(worst, off);
                    assertTrue(places.length + " wheels, off by " + off, off < 0.04);
                    assertEquals(0.0, MathUtil.angleDiffRad(end, pose.heading), 0.06);
                }
            }
        }
        System.out.println("swerve paths end at most " + worst + " m beside the point");
    }

    @Test
    public void theLoopCreatesNoGarbage() throws Exception {
        Rig rig = new Rig(SQUARE, null);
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
                rig.drive.setSpeeds(wish);
                rig.loop(0.01);
            }
            smallest = Math.min(smallest, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue("bytes: " + smallest, smallest < 2_000);
    }
}
