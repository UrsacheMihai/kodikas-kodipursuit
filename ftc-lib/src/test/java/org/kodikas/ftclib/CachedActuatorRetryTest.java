package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.Servo;
import java.lang.reflect.Proxy;
import org.junit.Test;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.CachedServo;
import org.kodikas.ftclib.hardware.PowerBudgeter;

public final class CachedActuatorRetryTest {
    private static final double DT_SECONDS = 0.02;
    private static final double EPSILON = 1e-9;

    @Test
    public void motorRetriesRejectedZeroWrite() {
        FakeWrite device = new FakeWrite();
        CachedMotor motor = new CachedMotor(device.proxy(DcMotorEx.class), null, null);
        motor.setTargetPower(0.4);
        assertTrue(motor.flush(DT_SECONDS));

        motor.setTargetPower(0.0);
        device.rejectNext = true;
        assertThrows(IllegalStateException.class, () -> motor.flush(DT_SECONDS));
        assertEquals(0.4, device.value, EPSILON);
        assertEquals(0.4, motor.getLastAppliedPower(), EPSILON);
        assertEquals(0.4, motor.getLastWrittenPower(), EPSILON);
        assertEquals(1L, motor.getHardwareWriteCount());

        assertTrue(motor.flush(DT_SECONDS));
        assertEquals(0.0, device.value, EPSILON);
        assertEquals(0.0, motor.getLastAppliedPower(), EPSILON);
        assertEquals(2L, motor.getHardwareWriteCount());
        assertFalse(motor.flush(DT_SECONDS));
    }

    @Test
    public void servoRetriesRejectedPositionWithoutAdvancingMovementTime() {
        FakeWrite device = new FakeWrite();
        CachedServo servo = new CachedServo(device.proxy(Servo.class));
        servo.setTargetPosition(0.55);
        assertTrue(servo.flush(1_000_000_000L, DT_SECONDS));

        servo.setTargetPosition(0.30);
        device.rejectNext = true;
        assertThrows(IllegalStateException.class, () -> servo.flush(2_000_000_000L, DT_SECONDS));
        assertEquals(0.55, device.value, EPSILON);
        assertEquals(0.55, servo.getLastWrittenPosition(), EPSILON);
        assertEquals(1.0, servo.getTimeSinceLastMoveSeconds(2_000_000_000L), EPSILON);
        assertEquals(1L, servo.getHardwareWriteCount());

        assertTrue(servo.flush(3_000_000_000L, DT_SECONDS));
        assertEquals(0.30, device.value, EPSILON);
        assertEquals(0.0, servo.getTimeSinceLastMoveSeconds(3_000_000_000L), EPSILON);
        assertEquals(2L, servo.getHardwareWriteCount());
        assertFalse(servo.flush(4_000_000_000L, DT_SECONDS));
    }

    @Test
    public void motorRestoresPreviousCommandAfterAnAmbiguousWrite() {
        FakeWrite device = new FakeWrite();
        CachedMotor motor = new CachedMotor(device.proxy(DcMotorEx.class), null, null);
        assertTrue(motor.flush(DT_SECONDS));

        motor.setTargetPower(0.4);
        device.applyThenRejectNext = true;
        assertThrows(IllegalStateException.class, () -> motor.flush(DT_SECONDS));
        assertEquals(0.4, device.value, EPSILON);

        motor.setTargetPower(0.0);
        assertTrue(motor.flush(DT_SECONDS));
        assertEquals(0.0, device.value, EPSILON);
    }

    @Test
    public void motorWritesReverseCurrentCorrectionBelowTheNormalDeadband() {
        FakeWrite device = new FakeWrite();
        PowerBudgeter budgeter = new PowerBudgeter();
        double supplyVolts = 12.0;
        double opposingSpeed = 1.5;
        budgeter.update(supplyVolts);
        CachedMotor motor = new CachedMotor(device.proxy(DcMotorEx.class),
                PowerBudgeter.PriorityTier.DRIVETRAIN, budgeter, 10.0);
        motor.setTargetPower(0.020);
        assertTrue(motor.flush(DT_SECONDS));
        assertEquals(0.020, device.value, EPSILON);

        motor.setMeasuredWheelSpeedMPerS(-opposingSpeed);
        double backEmf = PowerBudgeter.DRIVE_MOTOR_BACK_EMF_V_SEC_PER_RAD
                * opposingSpeed / PowerBudgeter.DRIVE_WHEEL_RADIUS_METERS;
        double safePower = (PowerBudgeter.MAX_SAFE_PLUGGING_CURRENT_AMPS
                * PowerBudgeter.DRIVE_MOTOR_ARMATURE_RESISTANCE_OHMS - backEmf) / supplyVolts;
        assertTrue(0.020 - safePower < CachedMotor.WRITE_DEADBAND);
        assertTrue(motor.flush(DT_SECONDS));
        assertEquals(safePower, device.value, EPSILON);
        assertFalse(motor.flush(DT_SECONDS));
    }

    private static final class FakeWrite {
        private double value;
        private boolean rejectNext;
        private boolean applyThenRejectNext;

        private <T> T proxy(Class<T> deviceType) {
            return deviceType.cast(Proxy.newProxyInstance(
                    deviceType.getClassLoader(), new Class<?>[] {deviceType}, (proxy, method, args) -> {
                        if (rejectNext) {
                            rejectNext = false;
                            throw new IllegalStateException("write rejected");
                        }
                        value = (Double) args[0];
                        if (applyThenRejectNext) {
                            applyThenRejectNext = false;
                            throw new IllegalStateException("write acknowledgment lost");
                        }
                        return null;
                    }));
        }
    }
}
