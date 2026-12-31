package org.kodikas.ftclib.drive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;

public class TankDriveTest {
    private static CachedMotor[] motors(int count) {
        CachedMotor[] m = new CachedMotor[count];
        for (int i = 0; i < count; i++) {
            m[i] = new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        }
        return m;
    }

    private static void run(TankDrive drive, double vx, double vy, double omega) {
        drive.setSpeeds(ChassisSpeeds.of(vx, vy, omega));
        drive.compute(0.02);
        drive.writeActuators();
    }

    private static void powers(CachedMotor[] side, double expected) {
        for (CachedMotor motor : side) {
            assertEquals(expected, motor.getLastAppliedPower(), 1.0e-9);
        }
    }

    @Test
    public void everyMotorOfASideDoesTheSame() {
        CachedMotor[] left = motors(3);
        CachedMotor[] right = motors(2);
        TankDrive drive = new TankDrive(4, 2.0, 8.0, left, right);
        run(drive, 1.0, 0.0, 0.0);
        powers(left, 0.5);
        powers(right, 0.5);
        run(drive, 0.0, 0.0, 2.0);
        powers(left, -0.25);
        powers(right, 0.25);
        run(drive, 0.5, 9.0, 0.0);
        powers(left, 0.25);
        powers(right, 0.25);
        assertEquals(1 << 4, drive.requirementMask());
        ChassisSpeeds wanted = new ChassisSpeeds();
        drive.getSpeedsInto(wanted);
        assertEquals(0.0, wanted.vy, 0.0);
    }

    @Test
    public void tooFastKeepsTheCurve() {
        CachedMotor[] left = motors(1);
        CachedMotor[] right = motors(1);
        TankDrive drive = new TankDrive(4, 2.0, 8.0, left, right);
        run(drive, 2.0, 0.0, 4.0);
        powers(left, 1.0 / 3.0);
        powers(right, 1.0);
    }

    @Test
    public void brokenNumbersAndStop() {
        CachedMotor[] left = motors(1);
        CachedMotor[] right = motors(1);
        TankDrive drive = new TankDrive(4, 2.0, 8.0, left, right);
        run(drive, 1.0, 0.0, 1.0);
        run(drive, Double.NaN, 0.0, 1.0);
        powers(left, 0.0);
        powers(right, 0.0);
        run(drive, 1.0, 0.0, 1.0);
        run(drive, 1.0, 0.0, Double.NEGATIVE_INFINITY);
        powers(right, 0.0);
        run(drive, 1.0, 0.0, 0.0);
        drive.stop();
        powers(left, 0.0);
        drive.compute(0.02);
        drive.writeActuators();
        powers(left, 0.0);
    }

    @Test
    public void mistakesInTheSetupAreNamed() {
        CachedMotor[] m = motors(1);
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(1, 0.0, 1.0, m, motors(1)));
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(1, 1.0, Double.NaN, m, motors(1)));
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(1, 1.0, 1.0, m, m));
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(1, 1.0, 1.0, m, motors(0)));
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(1, 1.0, 1.0, m, new CachedMotor[] {null}));
        assertThrows(IllegalArgumentException.class, () -> new TankDrive(-1, 1.0, 1.0, m, motors(1)));
    }
}
