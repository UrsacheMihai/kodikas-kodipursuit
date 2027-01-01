package org.kodikas.ftclib.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorSimple;
import java.lang.reflect.Method;
import org.junit.Test;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.FakeMotor;
import org.kodikas.ftclib.hardware.FakeRobot;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;

public class WheelFeedbackTest {
    private static final double TOP_TICKS = 2000.0;

    private final FakeRobot robot = new FakeRobot();
    private final FakeMotor strong = robot.addMotor("left", TOP_TICKS);
    private final FakeMotor weak = robot.addMotor("right", 0.8 * TOP_TICKS);
    private final CachedMotor left = cached(strong);
    private final CachedMotor right = cached(weak);
    private final TankDrive drive = new TankDrive(1, 2.0, 8.0, new CachedMotor[] {left}, new CachedMotor[] {right});

    private static CachedMotor cached(FakeMotor motor) {
        return new CachedMotor(motor.device(), PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
    }

    private void go(Drive with, double seconds, double vx, double vy, double omega) {
        with.setSpeeds(ChassisSpeeds.of(vx, vy, omega));
        robot.run(seconds, dt -> loop(with, dt));
    }

    private static void loop(Drive with, double dt) {
        with.readSensors(dt);
        with.compute(dt);
        with.writeActuators();
    }

    @Test
    public void nothingChangesUntilItIsTurnedOn() {
        go(drive, 2.0, 1.0, 0.0, 0.0);
        assertEquals(0.5, left.getLastAppliedPower(), 0.0);
        assertEquals(0.5, right.getLastAppliedPower(), 0.0);
        assertEquals(0.0, right.getMeasuredWheelSpeedMPerS(), 0.0);
        assertTrue(Double.isNaN(drive.getWheelSpeed(0)));
    }

    @Test
    public void aWeakWheelKeepsUpBetter() {
        go(drive, 2.0, 1.0, 0.0, 0.0);
        double before = strong.getSpeed() - weak.getSpeed();
        assertEquals(200.0, before, 1.0);
        drive.correctWheelSpeeds(0.8, TOP_TICKS);
        go(drive, 2.0, 1.0, 0.0, 0.0);
        double after = strong.getSpeed() - weak.getSpeed();
        assertTrue("from " + before + " to " + after, after > 0.0 && after < 0.65 * before);
        assertEquals(0.5, left.getLastAppliedPower(), 0.01);
        assertEquals(weak.getSpeed() / TOP_TICKS, drive.getWheelSpeed(1), 0.01);
        assertEquals(2.0 * weak.getSpeed() / TOP_TICKS, right.getMeasuredWheelSpeedMPerS(), 0.02);
    }

    @Test
    public void atFullSpeedTheStrongWheelWaits() {
        drive.correctWheelSpeeds(0.8, TOP_TICKS);
        go(drive, 2.0, 2.0, 0.0, 0.0);
        assertEquals(1.0, right.getLastAppliedPower(), 1.0e-9);
        assertTrue("power " + left.getLastAppliedPower(), left.getLastAppliedPower() < 0.95);
        assertTrue(strong.getSpeed() - weak.getSpeed() < 0.75 * 400.0);
    }

    @Test
    public void aLooseCableOrABrokenNumberGivesThePlainPower() {
        drive.correctWheelSpeeds(1.0, TOP_TICKS);
        weak.setEncoderLoose(true);
        go(drive, 1.0, 1.0, 0.0, 0.0);
        assertEquals(0.5, right.getLastAppliedPower(), 0.0);

        CachedMotor none = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        CachedMotor other = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        TankDrive onPaper = new TankDrive(1, 2.0, 8.0, new CachedMotor[] {none}, new CachedMotor[] {other});
        onPaper.correctWheelSpeeds(1.0, TOP_TICKS);
        go(onPaper, 0.1, 1.0, 0.0, 0.0);
        assertEquals(0.5, none.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aWheelThatShouldStandGetsNoPower() {
        drive.correctWheelSpeeds(1.0, TOP_TICKS);
        go(drive, 1.0, 2.0, 0.0, 0.0);
        drive.setSpeeds(new ChassisSpeeds());
        loop(drive, 0.02);
        assertEquals(0.0, left.getLastAppliedPower(), 0.0);
        go(drive, 1.0, 2.0, 0.0, 0.0);
        drive.stop();
        loop(drive, 0.02);
        assertEquals(0.0, left.getLastAppliedPower(), 0.0);
        assertEquals(0.0, right.getLastAppliedPower(), 0.0);
    }

    @Test
    public void itNeverAddsMoreThanAQuarter() {
        drive.correctWheelSpeeds(1.0, TOP_TICKS);
        go(drive, 2.0, 1.8, 0.0, 0.0);
        drive.setSpeeds(ChassisSpeeds.of(-1.0, 0.0, 0.0));
        loop(drive, 0.02);
        assertEquals(-0.75, left.getLastAppliedPower(), 1.0e-9);
        assertEquals(-0.75, right.getLastAppliedPower(), 1.0e-9);
    }

    @Test
    public void aReversedMotorCountsTheRightWay() {
        strong.device().setDirection(DcMotorSimple.Direction.REVERSE);
        drive.correctWheelSpeeds(0.5, TOP_TICKS);
        go(drive, 2.0, 1.0, 0.0, 0.0);
        assertEquals(0.5, drive.getWheelSpeed(0), 0.01);
        assertEquals(0.5, left.getLastAppliedPower(), 0.01);
    }

    @Test
    public void everyWheelMayHaveItsOwnNumber() {
        FakeMotor across = robot.addMotor("center", 1000.0);
        CachedMotor center = cached(across);
        HolonomicDrive hDrive = HolonomicDrive.hDrive(1, 2.0, 1.0, 8.0, 0.0, left, right, center);
        hDrive.correctWheelSpeeds(0.5, TOP_TICKS, 0.8 * TOP_TICKS, 1000.0);
        go(hDrive, 2.0, 1.0, 0.5, 0.0);
        for (int i = 0; i < 3; i++) {
            assertEquals(0.5, hDrive.getWheelSpeed(i), 0.01);
        }
        assertEquals(0.5, center.getMeasuredWheelSpeedMPerS(), 0.01);
        assertEquals(1.0, left.getMeasuredWheelSpeedMPerS(), 0.02);
    }

    @Test
    public void theWheelsOfAnXDriveRollSlowerThanTheRobot() {
        HolonomicDrive xDrive = HolonomicDrive.xDrive(1, 2.0, 2.0, 5.0, left, right,
                cached(robot.addMotor("a", TOP_TICKS)), cached(robot.addMotor("b", TOP_TICKS)));
        xDrive.correctWheelSpeeds(0.5, TOP_TICKS);
        go(xDrive, 2.0, 1.0, 0.0, 0.0);
        assertEquals(Math.sqrt(0.5), left.getMeasuredWheelSpeedMPerS(), 0.02);
    }

    @Test
    public void aSwerveWheelIsCorrectedToo() {
        SwerveSteering still = new SwerveSteering() {
            @Override
            public double readAngleRad() {
                return 0.0;
            }

            @Override
            public void setPower(double power) {
            }
        };
        SwerveSteering other = new SwerveSteering() {
            @Override
            public double readAngleRad() {
                return 0.0;
            }

            @Override
            public void setPower(double power) {
            }
        };
        SwerveDrive swerve = new SwerveDrive(1, 2.0,
                new SwerveModule(0.0, 0.2, left, still, 0.5, 0.0), new SwerveModule(0.0, -0.2, right, other, 0.5, 0.0));
        swerve.correctWheelSpeeds(0.8, TOP_TICKS);
        go(swerve, 2.0, 1.0, 0.0, 0.0);
        double apart = strong.getSpeed() - weak.getSpeed();
        assertTrue("apart " + apart, apart > 0.0 && apart < 0.65 * 200.0);
        assertEquals(weak.getSpeed() / TOP_TICKS, swerve.getWheelSpeed(1), 0.01);
    }

    private static SwerveSteering pointing(double degrees) {
        return new SwerveSteering() {
            @Override
            public double readAngleRad() {
                return Math.toRadians(degrees);
            }

            @Override
            public void setPower(double power) {
            }
        };
    }

    @Test
    public void aSwerveWheelThatRollsBackwardsOrPointsAside() {
        SwerveDrive swerve = new SwerveDrive(1, 2.0, new SwerveModule(0.0, 0.2, left, pointing(180), 0.5, 0.0),
                new SwerveModule(0.0, -0.2, right, pointing(92), 0.5, 0.0));
        swerve.correctWheelSpeeds(0.5, TOP_TICKS, 0.8 * TOP_TICKS);
        go(swerve, 2.0, 1.0, 0.0, 0.0);
        assertEquals(-0.5, left.getLastAppliedPower(), 0.01);
        assertEquals(-0.5, swerve.getWheelSpeed(0), 0.01);
        assertEquals(0.0, right.getLastAppliedPower(), 0.0);
    }

    @Test
    public void theCurrentLimitKnowsThatTheWheelsStillTurn() {
        PowerBudgeter budgeter = new PowerBudgeter(false);
        double[] back = new double[2];
        for (int i = 0; i < 2; i++) {
            CachedMotor a = new CachedMotor(robot.addMotor("a" + i, TOP_TICKS).device(),
                    PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
            CachedMotor b = new CachedMotor(robot.addMotor("b" + i, TOP_TICKS).device(),
                    PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
            TankDrive tank = new TankDrive(1, 2.0, 8.0, new CachedMotor[] {a}, new CachedMotor[] {b});
            if (i == 1) {
                tank.correctWheelSpeeds(0.3, TOP_TICKS);
            }
            go(tank, 2.0, 1.8, 0.0, 0.0);
            go(tank, 0.06, -1.8, 0.0, 0.0);
            back[i] = a.getLastAppliedPower();
        }
        assertTrue(back[0] + " and " + back[1], back[1] < 0.0 && back[1] > back[0] + 0.1);
    }

    @Test
    public void mistakesInTheSetupAreNamed() {
        for (double gain : new double[] {0.0, -0.1, 1.1, Double.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> drive.correctWheelSpeeds(gain, TOP_TICKS));
        }
        assertThrows(IllegalArgumentException.class, () -> drive.correctWheelSpeeds(0.5));
        assertThrows(IllegalArgumentException.class, () -> drive.correctWheelSpeeds(0.5, 1.0, 2.0, 3.0));
        assertThrows(IllegalArgumentException.class, () -> drive.correctWheelSpeeds(0.5, 0.0));
        assertThrows(IllegalArgumentException.class, () -> drive.correctWheelSpeeds(0.5, 2000.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> drive.getWheelSpeed(2));
        assertThrows(IllegalArgumentException.class, () -> drive.getWheelSpeed(-1));
    }

    @Test
    public void theLoopCreatesNoGarbage() throws Exception {
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        Object id = Thread.currentThread().getId();
        drive.correctWheelSpeeds(0.5, TOP_TICKS);
        go(drive, 1.0, 1.0, 0.0, 0.5);
        assertEquals(0.44, drive.getWheelSpeed(0), 0.03);
        long least = Long.MAX_VALUE;
        for (int round = 0; round < 6; round++) {
            long before = (Long) allocated.invoke(bean, id);
            for (int i = 0; i < 10_000; i++) {
                loop(drive, 0.01);
            }
            least = Math.min(least, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue(least + " bytes", least < 1_000);
    }
}
