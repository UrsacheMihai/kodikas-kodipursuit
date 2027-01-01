package org.kodikas.ftclib.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;

public class WheelMixerTest {
    private static CachedMotor motor() {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
    }

    private final CachedMotor left = motor();
    private final CachedMotor right = motor();
    private final WheelMixer mixer = new WheelMixer(2, new CachedMotor[] {left, right},
            new double[] {0.5, 0.5}, new double[] {0.2, -0.2}, new double[] {-0.1, 0.1}, new double[] {2.0, 2.0});

    private void drive(double vx, double vy, double omega) {
        mixer.want(vx, vy, omega);
        mixer.compute(0.02);
        mixer.write();
    }

    @Test
    public void everyWheelAddsItsThreeParts() {
        drive(1.0, 0.5, 2.0);
        assertEquals(0.5 + 0.1 - 0.2, left.getLastAppliedPower(), 1.0e-12);
        assertEquals(0.5 - 0.1 + 0.2, right.getLastAppliedPower(), 1.0e-12);
    }

    @Test
    public void tooMuchSpeedKeepsTheRatioOfTheWheels() {
        drive(4.0, 0.0, 10.0);
        assertEquals(1.0 / 3.0, left.getLastAppliedPower(), 1.0e-12);
        assertEquals(1.0, right.getLastAppliedPower(), 1.0e-12);
    }

    @Test
    public void aSpeedThatIsNotANumberStopsAllWheels() {
        double[][] bad = {{Double.NaN, 0.0, 0.0}, {1.0, Double.POSITIVE_INFINITY, 0.0},
            {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1.0}, {1.0, 1.0, Double.NaN}};
        for (double[] speed : bad) {
            drive(1.0, 0.0, 0.0);
            drive(speed[0], speed[1], speed[2]);
            assertEquals(0.0, left.getLastAppliedPower(), 0.0);
            assertEquals(0.0, right.getLastAppliedPower(), 0.0);
        }
        ChassisSpeeds copy = ChassisSpeeds.of(9.0, 9.0, 9.0);
        WheelMixer.copyUsable(1.0, 2.0, 3.0, copy);
        assertEquals(3.0, copy.omega, 0.0);
    }

    @Test
    public void stopForgetsTheSpeed() {
        drive(1.0, 0.0, 0.0);
        mixer.stop();
        assertEquals(0.0, left.getLastAppliedPower(), 0.0);
        mixer.compute(0.02);
        mixer.write();
        assertEquals(0.0, right.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aWeakBatteryKeepsTheRatioAndTheWish() {
        PowerBudgeter budgeter = new PowerBudgeter(false);
        budgeter.update(11.0);
        CachedMotor fast = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
        CachedMotor slow = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 0.0);
        fast.setTargetPower(1.0);
        slow.setTargetPower(0.5);
        for (int i = 0; i < 200; i++) {
            WheelMixer.write(new CachedMotor[] {fast, slow}, 0.02);
        }
        assertEquals(2.0, fast.getLastAppliedPower() / slow.getLastAppliedPower(), 1.0e-9);
        assertTrue(fast.getLastAppliedPower() > 0.0 && fast.getLastAppliedPower() <= 1.0);
        assertEquals(1.0, fast.getTargetPower(), 0.0);
        assertEquals(0.5, slow.getTargetPower(), 0.0);
    }

    @Test
    public void wrongMotorsAndNumbersAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> WheelMixer.check(-1, new CachedMotor[] {left}));
        assertThrows(IllegalArgumentException.class, () -> WheelMixer.check(16, new CachedMotor[] {left}));
        assertThrows(IllegalArgumentException.class, () -> WheelMixer.check(1, new CachedMotor[] {left, null}));
        assertThrows(IllegalArgumentException.class, () -> WheelMixer.check(1, new CachedMotor[] {left, right, left}));
        WheelMixer.check(15, new CachedMotor[] {left, right});
        assertTrue(WheelMixer.isUsable(1.5));
        for (double bad : new double[] {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.MIN_VALUE}) {
            assertFalse(WheelMixer.isUsable(bad));
        }
    }
}
