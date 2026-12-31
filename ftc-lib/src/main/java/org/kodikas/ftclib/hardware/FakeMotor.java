package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.exception.TargetPositionNotSetException;
import com.qualcomm.robotcore.hardware.DcMotorController;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.PIDCoefficients;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.hardware.configuration.typecontainers.MotorConfigurationType;
import java.util.function.DoubleUnaryOperator;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.CurrentUnit;
import org.kodikas.ftclib.math.MathUtil;

/**
 * A motor with an encoder for tests on a PC. It needs time to speed up, it can carry a weight and it can break.
 * Create it with {@link FakeRobot}.
 *
 * <p>{@link #device()} is what your robot code sees. Everything else is the truth, which only the test sees.
 * After a fault the two are not the same, and that is what you want to test. All positions here are encoder
 * ticks, and they grow when the motor gets positive power in the direction {@code FORWARD}.</p>
 *
 * <p>The numbers are simple ones and not measured on a real motor. In the modes with an encoder the fake hub uses
 * its own fixed gains, so it ignores the PIDF numbers that your code sets.</p>
 */
public final class FakeMotor {
    private static final double STEP_SECONDS = 0.001;
    private static final double NORMAL_SPEED_UP_SECONDS = 0.05;
    private static final double SHORTEST_SPEED_UP_SECONDS = 0.01;
    /** Without brake it takes this many times longer to stop. */
    private static final double ROLL_OUT = 5.0;
    private static final double STALL_AMPS = 9.2;
    private static final double SPEED_P = 2.0;
    private static final double SPEED_I = 10.0;
    private static final double POSITION_P = 10.0;
    private static final int USUAL_TOLERANCE = 5;

    private final double top;
    private final Device device = new Device();
    private double speedUpSeconds = NORMAL_SPEED_UP_SECONDS;
    private double low = Double.NEGATIVE_INFINITY;
    private double high = Double.POSITIVE_INFINITY;
    private DoubleUnaryOperator weight = ticks -> 0.0;

    private double ticks;
    private double speed;
    private double power;
    private double counted;

    private boolean encoderLoose;
    private boolean dead;
    private boolean swapped;
    private boolean blocked;
    private double blockedAbove = Double.POSITIVE_INFINITY;

    FakeMotor(double topTicksPerSecond) {
        top = FakeDevice.positive(topTicksPerSecond, "The top speed");
    }

    /** Returns the motor as your robot code sees it. */
    public DcMotorEx device() {
        return device;
    }

    // ------------------------------------------------------------------ what it moves

    /**
     * Sets the two places where the mechanism cannot go any farther, such as the bottom and the top of a lift.
     *
     * @param lowTicks  lower end, not above where the motor is now
     * @param highTicks upper end, not below where the motor is now
     * @return this motor
     */
    public FakeMotor setStops(double lowTicks, double highTicks) {
        if (!(lowTicks < highTicks) || !(ticks >= lowTicks && ticks <= highTicks)) {
            throw new IllegalArgumentException("The motor at " + ticks + " must be between its ends, got "
                    + lowTicks + " and " + highTicks);
        }
        low = lowTicks;
        high = highTicks;
        return this;
    }

    /**
     * Gives the motor something to carry that is equally heavy everywhere, such as a lift.
     *
     * @param holdPower power that just carries it. Without that power it sinks towards smaller ticks.
     * @return this motor
     */
    public FakeMotor setWeight(double holdPower) {
        FakeDevice.number(holdPower, "The weight");
        weight = ticks -> holdPower;
        return this;
    }

    /**
     * Gives the motor something to carry whose weight depends on the position, such as an arm.
     *
     * @param holdPower gets the position in ticks and returns the power that just carries it there
     * @return this motor
     */
    public FakeMotor setWeight(DoubleUnaryOperator holdPower) {
        if (holdPower == null) {
            throw new IllegalArgumentException("The weight is missing");
        }
        weight = holdPower;
        return this;
    }

    /**
     * Sets how slowly the motor changes its speed. After this time it has done 63 % of a change. It is 0.05 s
     * until you change it. A heavy flywheel may need 0.5 s or more.
     *
     * @param seconds at least 0.01
     * @return this motor
     */
    public FakeMotor setSpeedUpSeconds(double seconds) {
        if (!(seconds >= SHORTEST_SPEED_UP_SECONDS) || Double.isInfinite(seconds)) {
            throw new IllegalArgumentException("The time must be at least 0.01 s, got " + seconds);
        }
        speedUpSeconds = seconds;
        return this;
    }

    /**
     * Moves the mechanism by hand. The encoder counts along, unless it is loose.
     *
     * @param ticks new real position, between the two ends
     */
    public void moveTo(double ticks) {
        FakeDevice.number(ticks, "The position");
        if (ticks < low || ticks > high) {
            throw new IllegalArgumentException("The position must be from " + low + " to " + high + ", got " + ticks);
        }
        speed = 0.0;
        shift(ticks);
    }

    // ------------------------------------------------------------------ the truth

    /** Returns where the motor really is, in ticks. A reset or a loose encoder does not change it. */
    public double getTicks() {
        return ticks;
    }

    /** Returns how fast the motor really turns, in ticks per second. */
    public double getSpeed() {
        return speed;
    }

    /** Returns the power that really turned the motor in the last step, from -1 to 1. */
    public double getPower() {
        return power;
    }

    // ------------------------------------------------------------------ faults

    /**
     * Pulls out the encoder cable or plugs it in again. While it is out the count stands still, and what it
     * missed stays missing.
     *
     * @param loose true to pull it out
     */
    public void setEncoderLoose(boolean loose) {
        encoderLoose = loose;
    }

    /**
     * Pulls out the power cable or plugs it in again. The code cannot see that, except by the encoder and the
     * current.
     *
     * @param dead true to pull it out
     */
    public void setDead(boolean dead) {
        this.dead = dead;
    }

    /**
     * Swaps the two power wires, so the motor turns the other way while the encoder still counts the truth.
     *
     * @param swapped true to swap them, false to put them right
     */
    public void setPowerWiresSwapped(boolean swapped) {
        this.swapped = swapped;
    }

    /**
     * Holds the motor where it is, or lets it go again.
     *
     * @param blocked true to hold it
     */
    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    /**
     * Puts something in the way, so the mechanism cannot go up past this place. Down still works.
     *
     * @param ticks where it gets stuck, or {@code Double.POSITIVE_INFINITY} to take it away
     */
    public void setBlockedAbove(double ticks) {
        if (Double.isNaN(ticks)) {
            throw new IllegalArgumentException("The place is not a number");
        }
        blockedAbove = ticks;
    }

    // ------------------------------------------------------------------ physics

    void step(double dtSeconds) {
        if (dtSeconds == 0.0) {
            return;
        }
        int steps = Math.max(1, (int) Math.ceil(dtSeconds / STEP_SECONDS - 1.0e-9));
        for (int i = 0; i < steps; i++) {
            move(dtSeconds / steps);
        }
    }

    private void move(double dt) {
        boolean off = dead || !device.enabled;
        power = off ? 0.0 : (swapped ? -1.0 : 1.0) * device.output(dt);
        boolean rolls = off || power == 0.0 && device.zeroPower == DcMotorEx.ZeroPowerBehavior.FLOAT;
        double carried = FakeDevice.number(weight.applyAsDouble(ticks), "The weight");
        double pull = (power - carried) * top - (rolls ? speed / ROLL_OUT : speed);
        speed += pull * dt / speedUpSeconds;
        if (blocked) {
            speed = 0.0;
        }
        double next = ticks + speed * dt;
        double above = Math.max(ticks, Math.min(high, blockedAbove));
        if (next < low || next > above) {
            next = MathUtil.clamp(next, low, above);
            speed = 0.0;
        }
        shift(next);
    }

    private void shift(double next) {
        if (!encoderLoose) {
            counted += next - ticks;
        }
        ticks = next;
    }

    /** What the hub knows and does. Inside, forward is always the direction FORWARD. */
    private final class Device extends FakeDevice implements DcMotorEx {
        private Direction direction = Direction.FORWARD;
        private RunMode mode = RunMode.RUN_WITHOUT_ENCODER;
        private ZeroPowerBehavior zeroPower = ZeroPowerBehavior.BRAKE;
        private double command;
        private double zero;
        private double sum;
        private int target;
        private boolean targetSet;
        private int tolerance = USUAL_TOLERANCE;
        private boolean enabled = true;
        private double alertAmps = Double.NaN;

        Device() {
            super("FakeMotor");
        }

        private int sign() {
            return direction == Direction.REVERSE ? -1 : 1;
        }

        private double measuredSpeed() {
            return encoderLoose ? 0.0 : speed;
        }

        /** Power that the hub gives in the present mode. */
        double output(double dt) {
            if (mode == RunMode.STOP_AND_RESET_ENCODER) {
                return 0.0;
            }
            if (mode == RunMode.RUN_WITHOUT_ENCODER) {
                return command;
            }
            if (command == 0.0 && zeroPower == ZeroPowerBehavior.FLOAT) {
                sum = 0.0;
                return 0.0;
            }
            double wanted = command;
            if (mode == RunMode.RUN_TO_POSITION) {
                double limit = Math.abs(command);
                wanted = MathUtil.clamp(POSITION_P * (target - (counted - zero)) / top, -limit, limit);
            }
            double error = wanted - measuredSpeed() / top;
            sum = MathUtil.clamp(sum + SPEED_I * error * dt, -1.0, 1.0);
            return MathUtil.clamp(wanted + SPEED_P * error + sum, -1.0, 1.0);
        }

        @Override
        public void setPower(double wanted) {
            double clipped = Double.isNaN(wanted) ? 0.0 : MathUtil.clamp(wanted, -1.0, 1.0);
            command = mode == RunMode.RUN_TO_POSITION ? Math.abs(clipped) : sign() * clipped;
        }

        @Override
        public double getPower() {
            return mode == RunMode.RUN_TO_POSITION ? Math.abs(command) : sign() * command;
        }

        @Override
        public void setVelocity(double ticksPerSecond) {
            if (mode != RunMode.RUN_TO_POSITION) {
                setMode(RunMode.RUN_USING_ENCODER);
            }
            setPower(ticksPerSecond / top);
        }

        @Override
        public double getVelocity() {
            return sign() * measuredSpeed();
        }

        @Override
        public void setMode(RunMode wanted) {
            RunMode next = wanted.migrate();
            if (next == RunMode.RUN_TO_POSITION && !targetSet) {
                throw new TargetPositionNotSetException();
            }
            if (next == RunMode.STOP_AND_RESET_ENCODER) {
                command = 0.0;
                zero = counted;
            }
            if (next != mode) {
                sum = 0.0;
            }
            mode = next;
        }

        @Override
        public RunMode getMode() {
            return mode;
        }

        @Override
        public int getCurrentPosition() {
            return sign() * (int) Math.round(counted - zero);
        }

        @Override
        public void setTargetPosition(int position) {
            target = sign() * position;
            targetSet = true;
        }

        @Override
        public int getTargetPosition() {
            return sign() * target;
        }

        @Override
        public void setTargetPositionTolerance(int ticks) {
            tolerance = ticks;
        }

        @Override
        public int getTargetPositionTolerance() {
            return tolerance;
        }

        @Override
        public boolean isBusy() {
            return mode == RunMode.RUN_TO_POSITION && Math.abs(getTargetPosition() - getCurrentPosition()) > tolerance;
        }

        @Override
        public void setDirection(Direction direction) {
            this.direction = direction;
        }

        @Override
        public Direction getDirection() {
            return direction;
        }

        @Override
        public void setZeroPowerBehavior(ZeroPowerBehavior behavior) {
            if (behavior != ZeroPowerBehavior.BRAKE && behavior != ZeroPowerBehavior.FLOAT) {
                throw new IllegalArgumentException("The motor can only brake or float, got " + behavior);
            }
            zeroPower = behavior;
        }

        @Override
        public ZeroPowerBehavior getZeroPowerBehavior() {
            return zeroPower;
        }

        @Override
        @Deprecated
        public void setPowerFloat() {
            zeroPower = ZeroPowerBehavior.FLOAT;
            command = 0.0;
        }

        @Override
        public boolean getPowerFloat() {
            return zeroPower == ZeroPowerBehavior.FLOAT && command == 0.0;
        }

        @Override
        public void setMotorEnable() {
            enabled = true;
        }

        @Override
        public void setMotorDisable() {
            enabled = false;
        }

        @Override
        public boolean isMotorEnabled() {
            return enabled;
        }

        private double amps() {
            return power == 0.0 ? 0.0 : STALL_AMPS * Math.abs(power - speed / top);
        }

        @Override
        public double getCurrent(CurrentUnit unit) {
            return unit.convert(amps(), CurrentUnit.AMPS);
        }

        @Override
        public void setCurrentAlert(double current, CurrentUnit unit) {
            alertAmps = CurrentUnit.AMPS.convert(current, unit);
        }

        @Override
        public double getCurrentAlert(CurrentUnit unit) {
            return unit.convert(alert(), CurrentUnit.AMPS);
        }

        @Override
        public boolean isOverCurrent() {
            return amps() > alert();
        }

        private double alert() {
            if (Double.isNaN(alertAmps)) {
                throw new IllegalStateException("A real hub has its own current limit, which FakeMotor does not know."
                        + " Call setCurrentAlert first.");
            }
            return alertAmps;
        }

        // The fake hub has fixed gains, so new ones are accepted and change nothing.

        @Override
        @Deprecated
        public void setPIDCoefficients(RunMode mode, PIDCoefficients gains) {
        }

        @Override
        public void setPIDFCoefficients(RunMode mode, PIDFCoefficients gains) {
        }

        @Override
        public void setVelocityPIDFCoefficients(double p, double i, double d, double f) {
        }

        @Override
        public void setPositionPIDFCoefficients(double p) {
        }

        @Override
        @Deprecated
        public PIDCoefficients getPIDCoefficients(RunMode mode) {
            throw cannot("getPIDCoefficients");
        }

        @Override
        public PIDFCoefficients getPIDFCoefficients(RunMode mode) {
            throw cannot("getPIDFCoefficients");
        }

        @Override
        public void setVelocity(double angularSpeed, AngleUnit unit) {
            throw cannot("setVelocity with an angle, because it does not know the ticks of one turn");
        }

        @Override
        public double getVelocity(AngleUnit unit) {
            throw cannot("getVelocity with an angle, because it does not know the ticks of one turn");
        }

        @Override
        public MotorConfigurationType getMotorType() {
            throw cannot("getMotorType");
        }

        @Override
        public void setMotorType(MotorConfigurationType type) {
            throw cannot("setMotorType");
        }

        @Override
        public DcMotorController getController() {
            throw cannot("getController");
        }

        @Override
        public int getPortNumber() {
            throw cannot("getPortNumber");
        }
    }
}
