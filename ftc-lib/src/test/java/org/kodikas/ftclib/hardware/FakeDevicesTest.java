package org.kodikas.ftclib.hardware;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.exception.TargetPositionNotSetException;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.DistanceSensor;
import com.qualcomm.robotcore.hardware.PwmControl;
import com.qualcomm.robotcore.hardware.Servo;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.CurrentUnit;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.junit.Test;
import org.kodikas.ftclib.mechanism.Arm;
import org.kodikas.ftclib.mechanism.Lift;
import org.kodikas.ftclib.mechanism.PidController;

public class FakeDevicesTest {
    private static final double TOP = 2000.0;

    private final FakeRobot robot = new FakeRobot();

    private void wait(double seconds) {
        robot.run(seconds, dt -> { });
    }

    private static DcMotorEx withMode(FakeMotor motor, DcMotor.RunMode mode) {
        DcMotorEx device = motor.device();
        device.setMode(mode);
        return device;
    }

    // ------------------------------------------------------------------ robot

    @Test
    public void theClockOnlyMovesWhenTheTestSaysSo() {
        assertEquals(0.0, robot.getSeconds(), 0.0);
        int[] loops = {0};
        robot.run(1.0, dt -> {
            assertEquals(0.02, dt, 1.0e-12);
            assertEquals("the loop runs before things move", loops[0] * 0.02, robot.getSeconds(), 1.0e-9);
            loops[0]++;
        });
        assertEquals(50, loops[0]);
        assertEquals(1.0, robot.getSeconds(), 1.0e-9);
        robot.setLoopSeconds(0.1);
        robot.run(0.5, dt -> loops[0]++);
        assertEquals("slow loops", 55, loops[0]);
        robot.step(0.25);
        assertEquals(1.75, robot.getSeconds(), 1.0e-9);
        for (double bad : new double[] {-1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> robot.step(bad));
            assertThrows(IllegalArgumentException.class, () -> robot.run(bad, dt -> { }));
            assertThrows(IllegalArgumentException.class, () -> robot.setLoopSeconds(bad));
        }
        assertThrows(IllegalArgumentException.class, () -> robot.setLoopSeconds(0.0));
        assertThrows(IllegalArgumentException.class, () -> robot.run(1.0, null));
    }

    @Test
    public void theHardwareMapKnowsEveryPartByItsName() {
        FakeMotor motor = robot.addMotor("lift", TOP);
        FakeServo servo = robot.addServo("claw", 1.0);
        FakeDistanceSensor sensor = robot.addDistanceSensor("front", 2.0);
        assertSame(motor.device(), robot.hardwareMap().get(DcMotorEx.class, "lift"));
        assertSame(motor.device(), robot.hardwareMap().dcMotor.get("lift"));
        assertSame(servo.device(), robot.hardwareMap().get(Servo.class, "claw"));
        assertSame(sensor.device(), robot.hardwareMap().get(DistanceSensor.class, "front"));
        assertSame(servo.device(), robot.hardwareMap().servo.get("claw"));
        assertSame(servo.device(), robot.hardwareMap().tryGet(Servo.class, " claw "));
        assertNull(robot.hardwareMap().tryGet(Servo.class, "lift"));
        assertEquals(java.util.Collections.singletonList(motor.device()),
                robot.hardwareMap().getAll(DcMotor.class));
        FakeServo own = new FakeRobot().addServo("x", 1.0);
        robot.hardwareMap().put("own", own.device());
        assertSame(own.device(), robot.hardwareMap().get(Servo.class, "own"));
        assertThrows("a wrong name fails as on the robot", IllegalArgumentException.class,
                () -> robot.hardwareMap().get(DcMotorEx.class, "lfit"));
        assertThrows("a wrong type too", IllegalArgumentException.class,
                () -> robot.hardwareMap().get(CRServo.class, "claw"));
        assertThrows(IllegalArgumentException.class, () -> robot.addMotor("lift", TOP));
        assertThrows(IllegalArgumentException.class, () -> robot.addServo(" lift ", 1.0));
        assertThrows(IllegalArgumentException.class, () -> robot.addServo(null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> robot.addDistanceSensor(" ", 1.0));
        for (double bad : new double[] {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> robot.addMotor("m", bad));
            assertThrows(IllegalArgumentException.class, () -> robot.addServo("s", bad));
            assertThrows(IllegalArgumentException.class, () -> robot.addDistanceSensor("d", bad));
        }
        robot.addMotor("m", TOP);
    }

    // ------------------------------------------------------------------ motor

    @Test
    public void aMotorSpeedsUpAndCounts() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = withMode(motor, DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        device.setPower(0.5);
        assertEquals("nothing moves before the clock does", 0, device.getCurrentPosition());
        wait(0.06);
        assertTrue(device.getVelocity() > 400.0 && device.getVelocity() < 900.0);
        wait(1.0);
        assertEquals(1000.0, device.getVelocity(), 1.0);
        assertEquals(motor.getTicks(), device.getCurrentPosition(), 0.51);
        assertEquals(1010.0, motor.getTicks(), 15.0);
        assertEquals(0.5, motor.getPower(), 0.0);
        device.setPower(7.0);
        assertEquals("power is limited", 1.0, device.getPower(), 0.0);
        device.setPower(Double.NaN);
        assertEquals(0.0, device.getPower(), 0.0);
    }

    @Test
    public void theLengthOfALoopDoesNotChangeThePhysics() {
        FakeMotor motor = robot.addMotor("m", TOP);
        motor.device().setPower(1.0);
        robot.step(0.4);
        FakeRobot other = new FakeRobot();
        FakeMotor same = other.addMotor("m", TOP);
        same.device().setPower(1.0);
        for (int i = 0; i < 40; i++) {
            other.step(0.01);
        }
        assertEquals(motor.getTicks(), same.getTicks(), 1.0e-6);
        FakeRobot odd = new FakeRobot();
        FakeMotor third = odd.addMotor("m", TOP);
        third.device().setPower(1.0);
        for (int i = 0; i < 300; i++) {
            odd.step(0.4 / 300);
        }
        assertEquals(motor.getTicks(), third.getTicks(), 3.0);
    }

    @Test
    public void reverseTurnsPowerAndEncoderRoundTogether() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        device.setDirection(DcMotorSimple.Direction.REVERSE);
        assertEquals(DcMotorSimple.Direction.REVERSE, device.getDirection());
        device.setPower(0.5);
        wait(0.5);
        assertTrue(motor.getTicks() < -300.0);
        assertTrue(device.getCurrentPosition() > 300);
        assertTrue(device.getVelocity() > 900.0);
        assertEquals(0.5, device.getPower(), 0.0);
    }

    @Test
    public void resetStopsTheMotorAndStartsCountingAtZero() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        device.setPower(0.5);
        wait(0.5);
        device.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        assertEquals(0, device.getCurrentPosition());
        assertEquals(0.0, device.getPower(), 0.0);
        wait(0.5);
        int rest = device.getCurrentPosition();
        assertTrue("the real place did not jump", motor.getTicks() > 400.0);
        device.setPower(1.0);
        wait(0.5);
        assertEquals("the motor is off in this mode", rest, device.getCurrentPosition());
        device.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        wait(0.5);
        assertTrue("the SDK sends the last power again", device.getCurrentPosition() > rest + 500);
    }

    @Test
    public void aWeightSinksAndTheRightPowerHoldsIt() {
        FakeMotor lift = robot.addMotor("lift", 4000.0).setStops(0.0, 2500.0).setWeight(0.12);
        DcMotorEx device = lift.device();
        device.setPower(1.0);
        wait(2.0);
        assertEquals("the upper end", 2500.0, lift.getTicks(), 0.0);
        assertEquals(0.0, lift.getSpeed(), 0.0);
        device.setPower(0.12);
        wait(1.0);
        assertEquals(2500.0, lift.getTicks(), 1.0e-6);
        device.setPower(0.0);
        wait(0.5);
        double braked = 2500.0 - lift.getTicks();
        assertEquals(480.0 * 0.45, braked, 10.0);
        wait(10.0);
        assertEquals("the lower end", 0.0, lift.getTicks(), 0.0);
        lift.moveTo(2500.0);
        device.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        wait(0.5);
        assertTrue("without brake it falls faster", 2500.0 - lift.getTicks() > 1.5 * braked);
    }

    @Test
    public void aFlywheelNeedsTimeAndRollsOut() {
        FakeMotor wheel = robot.addMotor("wheel", TOP).setSpeedUpSeconds(0.5);
        DcMotorEx device = wheel.device();
        device.setPower(1.0);
        wait(0.5);
        assertEquals(TOP * (1.0 - Math.exp(-1.0)), wheel.getSpeed(), 10.0);
        wait(4.0);
        device.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        device.setPower(0.0);
        wait(0.5);
        assertTrue(wheel.getSpeed() > 0.7 * TOP);
        device.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        wait(1.0);
        assertTrue(wheel.getSpeed() < 0.2 * TOP);
    }

    @Test
    public void theHubHoldsASpeedUnderLoad() {
        FakeMotor motor = robot.addMotor("m", TOP).setWeight(0.2);
        DcMotorEx device = motor.device();
        device.setVelocity(800.0);
        assertEquals(DcMotor.RunMode.RUN_USING_ENCODER, device.getMode());
        wait(2.0);
        assertEquals(800.0, device.getVelocity(), 8.0);
        assertTrue(motor.getPower() > 0.55);
        device.setPower(-0.25);
        wait(2.0);
        assertEquals(-500.0, device.getVelocity(), 8.0);
        motor.setEncoderLoose(true);
        wait(2.0);
        assertEquals("the hub sees no speed and pushes harder", -1.0, motor.getPower(), 0.0);
    }

    @Test
    public void runToPositionGoesThereAndStays() {
        FakeMotor motor = robot.addMotor("m", TOP).setWeight(0.1);
        DcMotorEx device = motor.device();
        assertFalse(device.isBusy());
        assertThrows(TargetPositionNotSetException.class,
                () -> device.setMode(DcMotor.RunMode.RUN_TO_POSITION));
        device.setDirection(DcMotorSimple.Direction.REVERSE);
        device.setTargetPosition(1000);
        assertEquals(1000, device.getTargetPosition());
        device.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        device.setPower(-0.5);
        assertEquals("the sign does not matter", 0.5, device.getPower(), 0.0);
        assertTrue(device.isBusy());
        wait(1.0);
        assertTrue("not faster than asked", Math.abs(device.getVelocity()) < 1050.0);
        wait(3.0);
        assertEquals(1000.0, device.getCurrentPosition(), 5.0);
        assertTrue(motor.getTicks() < -990.0);
        assertFalse(device.isBusy());
        device.setTargetPosition(0);
        assertTrue(device.isBusy());
        wait(4.0);
        assertEquals(0.0, device.getCurrentPosition(), 5.0);
    }

    // ------------------------------------------------------------------ motor faults

    @Test
    public void aLooseEncoderStopsCountingWhileTheMotorRuns() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        device.setPower(0.5);
        wait(0.5);
        int last = device.getCurrentPosition();
        motor.setEncoderLoose(true);
        wait(1.0);
        assertEquals(last, device.getCurrentPosition());
        assertEquals(0.0, device.getVelocity(), 0.0);
        assertEquals(last + 1000.0, motor.getTicks(), 10.0);
        motor.setEncoderLoose(false);
        wait(1.0);
        assertEquals("what was missed stays missing", last + 1000.0, device.getCurrentPosition(), 10.0);
    }

    @Test
    public void aDeadMotorDoesNothing() {
        FakeMotor motor = robot.addMotor("m", TOP).setWeight(0.1).setStops(0.0, 1000.0);
        motor.moveTo(500.0);
        assertEquals("moved by hand, so the encoder counted", 500, motor.device().getCurrentPosition());
        motor.setDead(true);
        motor.device().setPower(1.0);
        wait(3.0);
        assertEquals("it even falls down", 0.0, motor.getTicks(), 0.0);
        assertEquals(1.0, motor.device().getPower(), 0.0);
        assertEquals(0.0, motor.getPower(), 0.0);
        assertEquals(0.0, motor.device().getCurrent(CurrentUnit.AMPS), 0.0);
        motor.setDead(false);
        wait(0.2);
        assertTrue(motor.getTicks() > 100.0);
    }

    @Test
    public void withSwappedPowerWiresTheEncoderStillTellsTheTruth() {
        FakeMotor motor = robot.addMotor("m", TOP);
        motor.setPowerWiresSwapped(true);
        motor.device().setPower(0.5);
        wait(0.5);
        assertTrue(motor.device().getCurrentPosition() < -300);
        assertEquals(0.5, motor.device().getPower(), 0.0);
        assertEquals(-0.5, motor.getPower(), 0.0);
    }

    @Test
    public void aBlockedMotorDrawsALotOfCurrent() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        device.setPower(1.0);
        wait(1.0);
        assertTrue(device.getCurrent(CurrentUnit.AMPS) < 0.5);
        double at = motor.getTicks();
        motor.setBlocked(true);
        wait(1.0);
        assertEquals(at, motor.getTicks(), 0.0);
        assertEquals(9.2, device.getCurrent(CurrentUnit.AMPS), 1.0e-9);
        assertEquals(9200.0, device.getCurrent(CurrentUnit.MILLIAMPS), 1.0e-6);
        device.setCurrentAlert(5.0, CurrentUnit.AMPS);
        assertEquals(5.0, device.getCurrentAlert(CurrentUnit.AMPS), 1.0e-9);
        assertTrue(device.isOverCurrent());
        motor.setBlocked(false);
        wait(1.0);
        assertFalse(device.isOverCurrent());
        assertTrue(motor.getTicks() > at + 1000.0);
    }

    @Test
    public void somethingInTheWayOnlyStopsTheWayUp() {
        FakeMotor motor = robot.addMotor("m", TOP).setStops(0.0, 2000.0);
        motor.setBlockedAbove(700.0);
        motor.device().setPower(1.0);
        wait(2.0);
        assertEquals(700.0, motor.getTicks(), 0.0);
        motor.setBlockedAbove(300.0);
        wait(0.5);
        assertEquals("nothing jumps", 700.0, motor.getTicks(), 0.0);
        motor.device().setPower(-0.5);
        wait(0.2);
        assertTrue(motor.getTicks() < 690.0);
        motor.setBlockedAbove(Double.POSITIVE_INFINITY);
        motor.device().setPower(1.0);
        wait(2.0);
        assertEquals(2000.0, motor.getTicks(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> motor.setBlockedAbove(Double.NaN));
    }

    @Test
    public void aDisabledMotorIsOff() {
        FakeMotor motor = robot.addMotor("m", TOP);
        motor.device().setPower(1.0);
        motor.device().setMotorDisable();
        assertFalse(motor.device().isMotorEnabled());
        wait(0.5);
        assertEquals(0.0, motor.getTicks(), 0.0);
        motor.device().setMotorEnable();
        wait(0.5);
        assertTrue(motor.getTicks() > 500.0);
    }

    @Test
    public void whatAFakeCannotDoSaysSo() {
        FakeMotor motor = robot.addMotor("m", TOP);
        UnsupportedOperationException error = assertThrows(UnsupportedOperationException.class,
                () -> motor.device().getVelocity(AngleUnit.RADIANS));
        assertTrue(error.getMessage(), error.getMessage().contains("FakeMotor"));
        assertThrows(UnsupportedOperationException.class, () -> motor.device().getMotorType());
        assertThrows(UnsupportedOperationException.class, () -> motor.device().getController());
        assertThrows(UnsupportedOperationException.class,
                () -> robot.addServo("s", 1.0).device().getController());
        motor.device().setVelocityPIDFCoefficients(1.0, 0.0, 0.0, 12.0);
        assertThrows(IllegalArgumentException.class, () -> motor.setStops(5.0, 5.0));
        assertThrows(IllegalArgumentException.class, () -> motor.setStops(Double.NaN, 5.0));
        assertThrows("the motor is not between them", IllegalArgumentException.class,
                () -> motor.setStops(5.0, 9.0));
        assertThrows(IllegalArgumentException.class, () -> motor.setWeight(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> motor.setWeight(null));
        assertThrows(IllegalArgumentException.class, () -> motor.setSpeedUpSeconds(0.001));
        assertThrows(IllegalArgumentException.class, () -> motor.setSpeedUpSeconds(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> motor.moveTo(Double.NaN));
        motor.setStops(-5.0, 5.0);
        assertThrows(IllegalArgumentException.class, () -> motor.moveTo(6.0));
    }

    @Test
    public void nobodyInventsTheCurrentLimitOfARealHub() {
        DcMotorEx device = robot.addMotor("m", TOP).device();
        assertThrows(IllegalStateException.class, device::isOverCurrent);
        assertThrows(IllegalStateException.class, () -> device.getCurrentAlert(CurrentUnit.AMPS));
        device.setCurrentAlert(5000.0, CurrentUnit.MILLIAMPS);
        assertFalse(device.isOverCurrent());
        assertEquals(5.0, device.getCurrentAlert(CurrentUnit.AMPS), 1.0e-9);
    }

    @Test
    public void tinyAndLongTimesKeepTheNumbersRight() {
        FakeMotor motor = robot.addMotor("m", TOP);
        motor.device().setPower(1.0);
        robot.step(1.0e-12);
        assertTrue("even a tiny time counts", motor.getTicks() > 0.0);
        robot.step(0.0);
        robot.step(3600.0);
        assertEquals(3600.0 * TOP, motor.getTicks(), 1.0e-3 * 3600.0 * TOP);
        assertEquals(TOP, motor.getSpeed(), 1.0);
        assertThrows("longer than an hour is a mistake", IllegalArgumentException.class, () -> robot.step(3601.0));
    }

    @Test
    public void floatLetsAWeightFallInEveryMode() {
        for (DcMotor.RunMode mode : new DcMotor.RunMode[] {DcMotor.RunMode.RUN_WITHOUT_ENCODER,
            DcMotor.RunMode.RUN_USING_ENCODER, DcMotor.RunMode.RUN_TO_POSITION}) {
            FakeMotor lift = robot.addMotor(mode.name(), 4000.0).setStops(0.0, 2500.0).setWeight(0.12);
            lift.moveTo(1000.0);
            lift.device().setTargetPosition(1000);
            lift.device().setMode(mode);
            lift.device().setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
            lift.device().setPower(0.0);
            wait(0.5);
            assertTrue(mode.name(), lift.getTicks() < 700.0);
        }
    }

    @Test
    public void reverseWorksInEveryModeAndAfterAReset() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        device.setDirection(DcMotorSimple.Direction.REVERSE);
        device.setVelocity(600.0);
        wait(1.0);
        assertEquals(600.0, device.getVelocity(), 10.0);
        assertEquals(-600.0, motor.getSpeed(), 10.0);
        device.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        assertEquals(0, device.getCurrentPosition());
        device.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        device.setPower(0.25);
        wait(1.0);
        assertEquals(500.0, device.getCurrentPosition(), 60.0);
    }

    @Test
    public void youChooseWhatCountsAsArrived() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        assertEquals(5, device.getTargetPositionTolerance());
        device.setTargetPosition(100);
        device.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        assertTrue(device.isBusy());
        device.setTargetPositionTolerance(100);
        assertEquals(100, device.getTargetPositionTolerance());
        assertFalse(device.isBusy());
    }

    @Test
    public void faultsCanComeTogetherAndBeRepaired() {
        FakeMotor motor = robot.addMotor("m", TOP);
        DcMotorEx device = motor.device();
        motor.setPowerWiresSwapped(true);
        device.setVelocity(500.0);
        wait(1.0);
        assertEquals("the hub pushes the wrong way until the end", -1.0, motor.getPower(), 0.0);
        assertTrue(device.getVelocity() < -1900.0);
        motor.setPowerWiresSwapped(false);
        wait(2.0);
        assertEquals(500.0, device.getVelocity(), 10.0);
        motor.setDead(true);
        motor.setBlocked(true);
        double at = motor.getTicks();
        wait(0.5);
        assertEquals(at, motor.getTicks(), 0.0);
        motor.setBlocked(false);
        wait(0.5);
        assertEquals("still dead", at, motor.getTicks(), 0.0);
        motor.setDead(false);
        wait(2.0);
        assertEquals(500.0, device.getVelocity(), 10.0);
    }

    // ------------------------------------------------------------------ servo and distance

    @Test
    public void aServoNeedsTimeAndObeysItsRange() {
        FakeServo servo = robot.addServo("s", 1.0);
        Servo device = servo.device();
        assertEquals("no command yet", 0.0, device.getPosition(), 0.0);
        assertEquals(0.5, servo.getPosition(), 0.0);
        wait(1.0);
        assertEquals("it stays without a command", 0.5, servo.getPosition(), 0.0);
        device.setPosition(1.0);
        assertEquals("the hub only knows the command", 1.0, device.getPosition(), 0.0);
        wait(0.2);
        assertEquals(0.7, servo.getPosition(), 1.0e-9);
        wait(1.0);
        assertEquals(1.0, servo.getPosition(), 1.0e-9);
        device.scaleRange(0.2, 0.6);
        device.setDirection(Servo.Direction.REVERSE);
        device.setPosition(0.25);
        wait(1.0);
        assertEquals("reversed first, then scaled", 0.5, servo.getPosition(), 1.0e-9);
        assertEquals(0.25, device.getPosition(), 1.0e-9);
        assertThrows(IllegalArgumentException.class, () -> device.scaleRange(0.6, 0.6));
        device.setPosition(5.0);
        assertEquals(1.0, device.getPosition(), 1.0e-9);
    }

    @Test
    public void aDeadOrBlockedServoStaysWhereItIs() {
        FakeServo servo = robot.addServo("s", 0.5);
        servo.setDead(true);
        servo.device().setPosition(1.0);
        wait(1.0);
        assertEquals(0.5, servo.getPosition(), 0.0);
        servo.setDead(false);
        wait(0.1);
        assertEquals(0.7, servo.getPosition(), 1.0e-9);
        servo.setBlocked(true);
        wait(1.0);
        assertEquals(0.7, servo.getPosition(), 1.0e-9);
        servo.setBlocked(false);
        wait(1.0);
        assertEquals(1.0, servo.getPosition(), 1.0e-9);
        servo.moveTo(0.1);
        assertEquals(0.1, servo.getPosition(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> servo.moveTo(1.1));
        assertThrows(IllegalArgumentException.class, () -> servo.moveTo(Double.NaN));
    }

    @Test
    public void aServoWithoutPulsesDoesNotMove() {
        FakeServo servo = robot.addServo("s", 0.5);
        PwmControl pulses = (PwmControl) servo.device();
        servo.device().setPosition(1.0);
        pulses.setPwmDisable();
        assertFalse(pulses.isPwmEnabled());
        wait(1.0);
        assertEquals(0.5, servo.getPosition(), 0.0);
        pulses.setPwmEnable();
        wait(1.0);
        assertEquals(1.0, servo.getPosition(), 1.0e-9);
    }

    @Test
    public void cachedServoCanUseIt() {
        FakeServo servo = robot.addServo("s", 0.5);
        CachedServo cached = new CachedServo(robot.hardwareMap().get(Servo.class, "s"));
        assertTrue(cached.setPwmRangeUs(500.0, 2500.0));
        cached.setTargetPosition(0.8);
        robot.run(1.0, dt -> cached.flush());
        assertEquals(0.8, servo.getPosition(), 1.0e-9);
    }

    @Test
    public void theDistanceSensorShowsWhatTheTestSays() {
        FakeDistanceSensor sensor = robot.addDistanceSensor("d", 2.0);
        DistanceSensor device = sensor.device();
        assertEquals("nothing in front", DistanceSensor.distanceOutOfRange, device.getDistance(DistanceUnit.CM), 0.0);
        sensor.setMeters(0.35);
        assertEquals(35.0, device.getDistance(DistanceUnit.CM), 1.0e-9);
        sensor.setMeters(2.5);
        assertEquals(DistanceSensor.distanceOutOfRange, device.getDistance(DistanceUnit.METER), 0.0);
        FakeMotor motor = robot.addMotor("m", TOP);
        sensor.setMeters(() -> 1.0 - motor.getTicks() / 4000.0);
        motor.device().setPower(1.0);
        wait(1.0);
        assertEquals(0.525, device.getDistance(DistanceUnit.METER), 0.02);
        sensor.setUnplugged(true);
        assertEquals(DistanceSensor.distanceOutOfRange, device.getDistance(DistanceUnit.MM), 0.0);
        sensor.setUnplugged(false);
        assertTrue(device.getDistance(DistanceUnit.MM) < 600.0);
        assertThrows(IllegalArgumentException.class, () -> sensor.setMeters(-0.1));
        assertThrows(IllegalArgumentException.class, () -> sensor.setMeters(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> sensor.setMeters(null));
    }

    // ------------------------------------------------------------------ with the rest of the library

    @Test
    public void theReadyMadeLiftWorksOnIt() {
        FakeMotor motor = robot.addMotor("lift", 4000.0).setStops(0.0, 2600.0).setWeight(0.12);
        Lift lift = new Lift(3, motor.device()::getCurrentPosition, 4000.0, 0.60, 0.12,
                new PidController(8.0, 0.0, 0.5, 0.0), cached(motor));
        lift.goTo(0.45);
        robot.run(2.0, dt -> loop(lift, dt));
        assertTrue(lift.isThere());
        assertEquals(1800.0, motor.getTicks(), 40.0);
        motor.setEncoderLoose(true);
        lift.goTo(0.1);
        robot.run(1.0, dt -> loop(lift, dt));
        assertTrue(lift.isJammed());
        assertEquals("the motor is off", 0.0, motor.getPower(), 0.0);
    }

    @Test
    public void theWeightCanFollowTheAngleOfAnArm() {
        FakeMotor motor = robot.addMotor("arm", 1500.0)
                .setWeight(ticks -> 0.2 * Math.cos(ticks / 500.0 - Math.toRadians(40.0)))
                .setStops(0.0, 1400.0);
        Arm arm = new Arm(4, motor.device()::getCurrentPosition, 500.0, Math.toRadians(-40.0),
                Math.toRadians(100.0), 0.2, new PidController(1.5, 0.0, 0.1, 0.0), cached(motor));
        arm.goTo(Math.toRadians(80.0));
        robot.run(3.0, dt -> loop(arm, dt));
        assertTrue(arm.isThere());
        assertEquals(500.0 * Math.toRadians(120.0), motor.getTicks(), 20.0);
        assertEquals(0.2 * Math.cos(Math.toRadians(80.0)), motor.getPower(), 0.05);
    }

    @Test
    public void aWholeOpModeRunsOnThePc() {
        FakeMotor motor = robot.addMotor("m", TOP);
        boolean[] stopped = {false};
        KodiOpMode opMode = new KodiOpMode() {
            private DcMotorEx device;

            @Override
            protected void onInit() {
                new LynxHubManager(hardwareMap, false).clearBulkCaches();
                device = hardwareMap.get(DcMotorEx.class, "m");
            }

            @Override
            protected void onLoop(double dtSeconds) {
                device.setPower(gamepad1.left_stick_y);
            }

            @Override
            protected void onStop() {
                device.setPower(0.0);
                stopped[0] = true;
            }
        };
        opMode.hardwareMap = robot.hardwareMap();
        opMode.gamepad1 = new com.qualcomm.robotcore.hardware.Gamepad();
        opMode.initialize();
        robot.run(0.5, opMode::tickInitLoop);
        opMode.startMatch();
        opMode.gamepad1.left_stick_y = 1.0f;
        robot.run(0.5, opMode::tickLoop);
        assertTrue(motor.getTicks() > 800.0);
        opMode.stopMatch();
        assertTrue(stopped[0]);
        wait(1.0);
        assertEquals(0.0, motor.getSpeed(), 1.0);
    }

    private static CachedMotor cached(FakeMotor motor) {
        CachedMotor cached = new CachedMotor(motor.device(),
                PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, null, 0.0);
        cached.configure(DcMotorSimple.Direction.FORWARD,
                DcMotor.RunMode.RUN_WITHOUT_ENCODER, DcMotor.ZeroPowerBehavior.BRAKE);
        return cached;
    }

    private static void loop(org.kodikas.ftclib.command.Subsystem part, double dt) {
        part.readSensors(dt);
        part.compute(dt);
        part.writeActuators();
    }
}
