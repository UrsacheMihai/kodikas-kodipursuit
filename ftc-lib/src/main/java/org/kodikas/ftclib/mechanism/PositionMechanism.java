package org.kodikas.ftclib.mechanism;

import java.util.function.IntSupplier;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.math.MathUtil;

/**
 * What {@link Lift} and {@link Arm} have in common: go to a position, stay there, and switch off when something
 * is in the way. A lift counts in meters, an arm in radians.
 *
 * <p>The motors stay off until the first {@link #goTo}. Register it with your OpMode's scheduler, which then
 * runs it in every loop. Allocates {@code 0 bytes/tick}.</p>
 */
public abstract class PositionMechanism implements Subsystem {
    /** This much more power than holding needs counts as pushing. */
    private static final double PUSH_POWER = 0.30;
    /** Pushing this long without getting anywhere means that something is in the way. */
    private static final double JAM_SECONDS = 0.40;
    /** A weaker push that does not reach the target is a jam too, but it gets more time. */
    private static final double WEAK_PUSH_POWER = 0.15;
    private static final double WEAK_JAM_SECONDS = 1.5;
    private static final int RANGE_STEPS = 100;
    /** After a jam the motors stay off at least this long, so they cannot burn out. */
    private static final double PAUSE_SECONDS = 1.0;
    /** Holding alone may not need more power than this, or the motors get too hot. */
    private static final double MAX_HOLD_POWER = 0.50;
    private static final int LAST_ID = 15;

    private final int id;
    private final IntSupplier encoder;
    private final double ticksPerUnit;
    private final double lowest;
    private final double highest;
    private final double jamDistance;
    private final PidController pid;
    private final CachedMotor[] motors;

    /** Largest power that is only needed to carry the weight. */
    final double holdPower;

    private double maxUp;
    private double maxDown;
    private double tolerance;
    private double zeroTicks;
    private double position;
    private double target = Double.NaN;
    private double dt;

    private int pushSide;
    private double pushFrom;
    private double pushSeconds;
    private double hardPushSeconds;
    private boolean jammed;
    private boolean tryAgain;
    private double offSeconds;

    PositionMechanism(int id, IntSupplier encoder, double ticksPerUnit, double lowest, double highest,
            double holdPower, PidController pid, CachedMotor[] motors,
            double maxUp, double maxDown, double tolerance, double jamDistance) {
        if (id < 0 || id > LAST_ID) {
            throw new IllegalArgumentException("The subsystem number must be from 0 to 15, got " + id);
        }
        if (encoder == null || pid == null) {
            throw new IllegalArgumentException("An encoder and a PidController are needed");
        }
        if (!isNumber(ticksPerUnit) || ticksPerUnit == 0.0) {
            throw new IllegalArgumentException("The encoder ticks per unit cannot be " + ticksPerUnit);
        }
        if (!isNumber(lowest) || !isNumber(highest) || lowest >= highest) {
            throw new IllegalArgumentException("The highest position must be above the lowest, got "
                    + lowest + " and " + highest);
        }
        if (!(holdPower >= 0.0 && holdPower <= MAX_HOLD_POWER)) {
            throw new IllegalArgumentException("The power that holds the weight must be from 0 to 0.5, got "
                    + holdPower);
        }
        if (motors == null || motors.length == 0) {
            throw new IllegalArgumentException("At least one motor is needed");
        }
        this.motors = motors.clone();
        for (CachedMotor motor : this.motors) {
            if (motor == null) {
                throw new IllegalArgumentException("One of the motors is null");
            }
        }
        this.id = id;
        this.encoder = encoder;
        this.ticksPerUnit = ticksPerUnit;
        this.lowest = lowest;
        this.highest = highest;
        this.holdPower = holdPower;
        this.pid = pid;
        this.maxUp = maxUp;
        this.maxDown = maxDown;
        this.tolerance = tolerance;
        this.jamDistance = jamDistance;
        setPosition(lowest);
    }

    /** Power that carries the weight at this position. */
    abstract double powerToHold(double position);

    /**
     * Returns the subsystem number you chose.
     *
     * @return number from 0 to 15
     */
    @Override
    public final int subsystemId() {
        return id;
    }

    /**
     * Goes to a position and stays there. A target outside the limits becomes the nearest limit.
     *
     * <p>After a jam this tries again, but the motors rest for at least one second first.</p>
     *
     * @param position meters for a lift, radians for an arm
     */
    public final void goTo(double position) {
        if (!isNumber(position)) {
            throw new IllegalArgumentException("The target is not a number: " + position);
        }
        target = MathUtil.clamp(position, lowest, highest);
        tryAgain = true;
    }

    /**
     * Creates a command that goes to a position. It ends when the mechanism is there or when the time is up, so
     * check {@link #isThere()} if the next step depends on it. If something else interrupts the command, the
     * mechanism stays where it is.
     *
     * @param position   meters for a lift, radians for an arm
     * @param maxSeconds longest time to wait, greater than 0
     * @return new command that needs this mechanism
     */
    public final Command moveTo(double position, double maxSeconds) {
        if (!isNumber(position)) {
            throw new IllegalArgumentException("The target is not a number: " + position);
        }
        if (!isNumber(maxSeconds) || maxSeconds <= 0.0) {
            throw new IllegalArgumentException("The time limit must be greater than 0, got " + maxSeconds);
        }
        return new MoveTo(this, position, maxSeconds);
    }

    /**
     * Switches the motors off now. They stay off until the next {@link #goTo}, and a lift or an arm may sink.
     * Call it in {@code onStop()}.
     */
    public final void stop() {
        target = Double.NaN;
        tryAgain = false;
        pushSide = 0;
        pid.reset();
        MotorShutdown.stopAll(motors);
    }

    /**
     * Tells the mechanism where it is right now, for example when a touch sensor at the bottom is pressed, or in
     * TeleOp when Auto left it somewhere else.
     *
     * @param position real position now, in meters for a lift and in radians for an arm
     */
    public final void setPosition(double position) {
        if (!isNumber(position)) {
            throw new IllegalArgumentException("The position is not a number: " + position);
        }
        zeroTicks = encoder.getAsInt() - position * ticksPerUnit;
        this.position = position;
        pushSide = 0;
        pid.reset();
    }

    /**
     * Limits the motor power. Start with small numbers when you try it for the first time.
     *
     * @param up   most power towards the highest position, more than the power that holds the weight, up to 1
     * @param down most power towards the lowest position, more than 0, up to 1. An arm that goes past straight up
     *             needs more, because it has to lift its weight on the way back.
     */
    public final void limitPower(double up, double down) {
        double leastDown = 0.0;
        for (int i = 0; i <= RANGE_STEPS; i++) {
            leastDown = Math.max(leastDown, -powerToHold(lowest + (highest - lowest) * i / RANGE_STEPS));
        }
        if (!(up > holdPower && up <= 1.0) || !(down > leastDown && down <= 1.0)) {
            throw new IllegalArgumentException("Up must be above " + holdPower
                    + " and down above " + leastDown + ", both at most 1, got " + up + " and " + down);
        }
        maxUp = up;
        maxDown = down;
    }

    /**
     * Sets how close is close enough for {@link #isThere()}.
     *
     * @param tolerance meters for a lift, radians for an arm, greater than 0
     */
    public final void setTolerance(double tolerance) {
        if (!isNumber(tolerance) || tolerance <= 0.0) {
            throw new IllegalArgumentException("The tolerance must be greater than 0, got " + tolerance);
        }
        this.tolerance = tolerance;
    }

    /** Returns where it was in the last loop, in meters for a lift and in radians for an arm. */
    public final double getPosition() {
        return position;
    }

    /** Returns where it should go, or {@code NaN} before the first {@link #goTo} and after {@link #stop()}. */
    public final double getTarget() {
        return target;
    }

    /** Returns true when it is close enough to its target and not jammed. */
    public final boolean isThere() {
        return !jammed && (Math.abs(target - position) < tolerance
                || target == lowest && position < lowest + tolerance); // it lies on its stop
    }

    /**
     * Returns true when the motors were switched off because they pushed and nothing moved the right way. Something
     * is in the way, or the encoder cable is loose, or the encoder counts the wrong way.
     */
    public final boolean isJammed() {
        return jammed;
    }

    /**
     * Reads the encoder. The scheduler calls it once per loop, before {@link #compute(double)}.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public final void readSensors(double dtSeconds) {
        dt = usableTime(dtSeconds);
        position = (encoder.getAsInt() - zeroTicks) / ticksPerUnit;
    }

    /**
     * Works out the power and looks for a jam. The scheduler calls it once per loop.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public final void compute(double dtSeconds) {
        double seconds = usableTime(dtSeconds);
        double power = 0.0;
        if (jammed) {
            offSeconds += seconds;
            if (tryAgain && offSeconds >= PAUSE_SECONDS) {
                jammed = false;
                pushSide = 0;
                pid.reset();
            }
        }
        if (!jammed && !Double.isNaN(target)) {
            tryAgain = false;
            power = findPower(seconds);
        }
        for (CachedMotor motor : motors) {
            motor.setTargetPower(power);
        }
    }

    /** Sends the power to every motor. The scheduler calls it once per loop, after {@link #compute(double)}. */
    @Override
    public final void writeActuators() {
        for (CachedMotor motor : motors) {
            motor.flush(dt);
        }
    }

    private double findPower(double dtSeconds) {
        if (target == lowest && position < lowest + tolerance) {
            pushSide = 0;
            pid.reset();
            return 0.0; // it lies on its stop
        }
        double hold = powerToHold(position);
        double wanted = hold + pid.calculate(target, position, dtSeconds);
        double power = MathUtil.clamp(wanted, -maxDown, maxUp);
        double push = Math.abs(power - hold);
        boolean hard = push > PUSH_POWER || power != wanted;
        boolean pushes = hard || push > WEAK_PUSH_POWER && Math.abs(target - position) >= tolerance;
        int side = pushes ? (int) Math.signum(wanted - hold) : 0;
        if (side != pushSide || (position - pushFrom) * side > jamDistance) {
            pushSide = side;
            pushFrom = position;
            pushSeconds = 0.0;
            hardPushSeconds = 0.0;
        } else if (side != 0) {
            pushSeconds += dtSeconds;
            hardPushSeconds += hard ? dtSeconds : 0.0;
            if (hard ? hardPushSeconds > JAM_SECONDS : pushSeconds > WEAK_JAM_SECONDS) {
                jammed = true;
                offSeconds = 0.0;
                return 0.0;
            }
        }
        return power;
    }

    private static double usableTime(double seconds) {
        return seconds > 0.0 && isNumber(seconds) ? seconds : 0.0;
    }

    private static boolean isNumber(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static final class MoveTo implements Command {
        private final PositionMechanism mechanism;
        private final double goal;
        private final double maxSeconds;
        private double seconds;

        MoveTo(PositionMechanism mechanism, double goal, double maxSeconds) {
            this.mechanism = mechanism;
            this.goal = goal;
            this.maxSeconds = maxSeconds;
        }

        @Override
        public int requirementsMask() {
            return mechanism.requirementMask();
        }

        @Override
        public void init() {
            seconds = 0.0;
            mechanism.goTo(goal);
        }

        @Override
        public void execute(double dtSeconds) {
            seconds += usableTime(dtSeconds);
        }

        @Override
        public boolean isFinished() {
            return mechanism.isThere() || seconds >= maxSeconds;
        }

        @Override
        public void end(boolean interrupted) {
            if (interrupted && mechanism.jammed) {
                mechanism.tryAgain = false;
            } else if (interrupted && !Double.isNaN(mechanism.target)) {
                mechanism.goTo(mechanism.position);
            }
        }
    }
}
