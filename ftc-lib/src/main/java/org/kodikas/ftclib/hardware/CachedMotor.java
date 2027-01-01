package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import org.kodikas.ftclib.math.MathUtil;

/**
 * Zero-allocation {@link DcMotorEx} actuator wrapper with integrated {@link PowerBudgeter}
 * priority scaling, slew-rate limiting, and a {@code 0.002} hub write deduplication deadband.
 *
 * <p>Avoids redundant RS-485/USB Lynx motor power packets whenever the budgeted motor power
 * changes by less than {@link #WRITE_DEADBAND} ({@code 0.002}), while always flushing exact
 * {@code 0.0} stop commands and sign changes immediately.</p>
 *
 * <p>Allocation guarantee: {@code 0 bytes/tick} inside {@link #setTargetPower(double)},
 * {@link #setMeasuredWheelSpeedMPerS(double)}, and {@link #flush(double)}.</p>
 */
public final class CachedMotor {

    /** Minimum power change required to issue a physical Lynx hub write packet. */
    public static final double WRITE_DEADBAND = 0.002;

    private final DcMotorEx motor;
    private final PowerBudgeter.PriorityTier priorityTier;
    private final PowerBudgeter powerBudgeter;

    private double maxSlewRatePerSec;
    private double targetPower = 0.0;
    private double measuredWheelSpeedMPerS = 0.0;
    private double lastAppliedPower = 0.0;
    private double lastWrittenPower = Double.NaN;
    private boolean writeUnconfirmed;
    private long hardwareWriteCount = 0L;
    private long deadbandSkipCount = 0L;

    /**
     * Constructs a cached motor wrapper with default unlimited nominal slew rate (slew-limited
     * automatically during battery droop below {@link PowerBudgeter#VOLTAGE_CLAMP_THRESHOLD} = 10.6 V).
     *
     * @param motor         underlying FTC {@link DcMotorEx} (may be {@code null} in pure-JVM tests)
     * @param priorityTier  power budgeter priority tier
     * @param powerBudgeter centralized power budgeter instance
     */
    public CachedMotor(
            DcMotorEx motor,
            PowerBudgeter.PriorityTier priorityTier,
            PowerBudgeter powerBudgeter) {
        this(motor, priorityTier, powerBudgeter, 0.0);
    }

    /**
     * Constructs a cached motor wrapper with an explicit maximum acceleration slew rate.
     *
     * @param motor             underlying FTC {@link DcMotorEx} (may be {@code null} in pure-JVM tests)
     * @param priorityTier      power budgeter priority tier
     * @param powerBudgeter     centralized power budgeter instance
     * @param maxSlewRatePerSec maximum normalized power rate of change per second (or {@code 0.0} for no nominal slew limit)
     */
    public CachedMotor(
            DcMotorEx motor,
            PowerBudgeter.PriorityTier priorityTier,
            PowerBudgeter powerBudgeter,
            double maxSlewRatePerSec) {
        this.motor = motor;
        this.priorityTier = (priorityTier != null) ? priorityTier : PowerBudgeter.PriorityTier.DRIVETRAIN;
        this.powerBudgeter = powerBudgeter;
        setMaxSlewRatePerSec(maxSlewRatePerSec);
    }

    /**
     * Configures the motor direction, run mode, and zero-power brake/float behavior once during {@code init()}.
     *
     * @param direction         forward or reverse polarity
     * @param runMode           motor run mode (typically {@code RUN_WITHOUT_ENCODER})
     * @param zeroPowerBehavior {@code BRAKE} or {@code FLOAT}
     */
    public void configure(
            DcMotorSimple.Direction direction,
            DcMotor.RunMode runMode,
            DcMotor.ZeroPowerBehavior zeroPowerBehavior) {
        if (motor == null) {
            return;
        }
        if (direction != null) {
            motor.setDirection(direction);
        }
        if (runMode != null) {
            if (runMode == DcMotor.RunMode.RUN_WITHOUT_ENCODER) {
                motor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            }
            motor.setMode(runMode);
        }
        if (zeroPowerBehavior != null) {
            motor.setZeroPowerBehavior(zeroPowerBehavior);
        }
    }

    /**
     * Queues the desired normalized motor power in {@code [-1.0, 1.0]} to be budgeted and flushed
     * during Stage 4 ({@link #flush(double)}).
     *
     * @param power desired normalized motor power
     */
    public void setTargetPower(double power) {
        if (Double.isFinite(power)) {
            this.targetPower = MathUtil.clamp(power, -1.0, 1.0);
        } else {
            this.targetPower = 0.0;
        }
    }

    /**
     * Updates the latest measured linear wheel speed in meters per second (signed with motor positive
     * direction) for reverse-plugging back-EMF current limiting in {@link PowerBudgeter}.
     *
     * <p>Allocation guarantee: {@code 0 bytes/tick}.</p>
     *
     * @param wheelSpeedMPerS measured linear wheel speed in m/s (non-finite inputs are treated as {@code 0.0})
     */
    public void setMeasuredWheelSpeedMPerS(double wheelSpeedMPerS) {
        this.measuredWheelSpeedMPerS = Double.isFinite(wheelSpeedMPerS) ? wheelSpeedMPerS : 0.0;
    }

    /**
     * Reads how fast the motor turns now.
     *
     * @return encoder ticks per second, positive in the direction of positive power; {@code NaN} without a motor
     */
    public double readTicksPerSecond() {
        return motor == null ? Double.NaN : motor.getVelocity();
    }

    /** Returns the wheel speed you last passed in, in m/s. */
    public double getMeasuredWheelSpeedMPerS() {
        return measuredWheelSpeedMPerS;
    }

    /**
     * Applies {@link PowerBudgeter} tier voltage scaling and slew-rate limiting, then writes to
     * hardware if the change from {@link #getLastWrittenPower()} exceeds {@code 0.002},
     * the command transitions to exact {@code 0.0}, or the existing command must be reduced to
     * stay within the modeled reversal-current limit.
     *
     * <p>Allocation guarantee: {@code 0 bytes/tick}.</p>
     *
     * @param dtSeconds elapsed loop time in seconds
     * @return {@code true} if a hardware write packet was issued; {@code false} if deduplicated by deadband
     */
    public boolean flush(double dtSeconds) {
        return flush(dtSeconds, this.powerBudgeter);
    }

    /**
     * Applies tier voltage scaling and slew-rate limiting using the provided {@code budgeter},
     * then writes to hardware if the {@code 0.002} deadband is exceeded.
     *
     * <p>Allocation guarantee: {@code 0 bytes/tick}.</p>
     *
     * @param dtSeconds elapsed loop time in seconds
     * @param budgeter  power budgeter instance
     * @return {@code true} if a hardware write packet was issued; {@code false} if deduplicated
     */
    public boolean flush(double dtSeconds, PowerBudgeter budgeter) {
        double applied;
        if (budgeter != null) {
            applied = budgeter.computeBudgetedPower(
                    priorityTier,
                    targetPower,
                    lastAppliedPower,
                    measuredWheelSpeedMPerS,
                    dtSeconds,
                    maxSlewRatePerSec);
        } else {
            applied = targetPower;
        }

        boolean firstWrite = Double.isNaN(lastWrittenPower);
        boolean exactStopTransition = (applied == 0.0 && lastWrittenPower != 0.0);
        boolean signFlip = (!firstWrite && applied * lastWrittenPower < 0.0);
        boolean exceedsDeadband = firstWrite || Math.abs(applied - lastWrittenPower) >= WRITE_DEADBAND;
        boolean correctsRetainedReversePower = budgeter != null
                && priorityTier == PowerBudgeter.PriorityTier.DRIVETRAIN
                && !exceedsDeadband
                && Math.abs(applied) < Math.abs(lastWrittenPower)
                && budgeter.isDrivetrainPluggingPowerAboveLimit(lastWrittenPower, measuredWheelSpeedMPerS);

        if (writeUnconfirmed || exceedsDeadband || exactStopTransition || signFlip || correctsRetainedReversePower) {
            if (motor != null) {
                writeUnconfirmed = true;
                motor.setPower(applied);
                writeUnconfirmed = false;
            }
            lastWrittenPower = applied;
            lastAppliedPower = applied;
            hardwareWriteCount++;
            return true;
        }

        lastAppliedPower = applied;
        deadbandSkipCount++;
        return false;
    }

    /**
     * Computes the effective voltage applied across this motor terminals:
     * \(V_{\text{eff}} = |u_{\text{applied}}| \cdot V_{\text{batt}}\).
     *
     * <p>Used by the outtake feeder subsystem to integrate voltage-compensated gecko belt displacement
     * \(\Delta s_{\text{feed}} += v_{\text{nom}} (V_{\text{eff}} / 12.0\text{ V}) \Delta t\).</p>
     *
     * @param budgeter power budgeter providing current battery voltage
     * @return effective applied terminal voltage in volts
     */
    public double getEffectiveVoltage(PowerBudgeter budgeter) {
        double vBatt = (budgeter != null)
                ? budgeter.getCurrentBatteryVoltage()
                : PowerBudgeter.NOMINAL_VOLTAGE;
        return Math.abs(lastAppliedPower) * vBatt;
    }

    /**
     * Computes the effective voltage applied across this motor using its bound {@link PowerBudgeter}.
     *
     * @return effective applied terminal voltage in volts
     */
    public double getEffectiveVoltage() {
        return getEffectiveVoltage(this.powerBudgeter);
    }

    /**
     * Returns the factor for a whole group of drive motors that keeps their powers in the same
     * relation when the battery correction raises them. Multiply the power of every motor of the
     * group by the smallest factor of the group. It is 1 for motors of another tier.
     *
     * @param largestPower the largest power in the group, without its sign
     */
    public double getGroupPowerScale(double largestPower) {
        return powerBudgeter == null || priorityTier != PowerBudgeter.PriorityTier.DRIVETRAIN
                ? 1.0
                : powerBudgeter.limitDrivetrainRequestScale(largestPower);
    }

    /** Returns the power you asked for. */
    public double getTargetPower() {
        return targetPower;
    }

    /** Returns the power after the battery and ramp limits, from -1 to 1. */
    public double getLastAppliedPower() {
        return lastAppliedPower;
    }

    /** Returns the power last sent to the hub. It is {@code NaN} until the first write. */
    public double getLastWrittenPower() {
        return lastWrittenPower;
    }

    /** Returns how important this motor is when the battery is low. */
    public PowerBudgeter.PriorityTier getPriorityTier() {
        return priorityTier;
    }

    /**
     * Sets how fast the power may rise, in power per second. 5.0 means from 0 to full in 0.2 s,
     * and 0 means no ramp. With a weak battery {@link PowerBudgeter} still slows the rise for the
     * drivetrain and the helper motors.
     */
    public void setMaxSlewRatePerSec(double maxSlewRatePerSec) {
        if (Double.isFinite(maxSlewRatePerSec)) {
            this.maxSlewRatePerSec = Math.max(0.0, maxSlewRatePerSec);
        }
    }

    /** Returns how fast the power may rise, in power per second. 0 means no ramp. */
    public double getMaxSlewRatePerSec() {
        return maxSlewRatePerSec;
    }

    /** Returns how many times a power was really sent to the hub. */
    public long getHardwareWriteCount() {
        return hardwareWriteCount;
    }

    /** Returns how many writes were saved because the power had hardly changed. */
    public long getDeadbandSkipCount() {
        return deadbandSkipCount;
    }

    /**
     * Returns the motor object of the FTC SDK, for example to read its encoder. Do not set its
     * power there: this class would not know about it.
     */
    public DcMotorEx getRawMotor() {
        return motor;
    }
}
