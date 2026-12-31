package org.kodikas.ftclib.mechanism;

import org.kodikas.ftclib.math.MathUtil;

/**
 * Turns "how far away am I" into a motor power. The D part uses the measured speed, so a new target gives no
 * jerk, and the I part has a limit, so it cannot grow while something is blocked. Allocates {@code 0 bytes/tick}.
 */
public final class PidController {
    private double kP;
    private double kI;
    private double kD;
    private double maxFromI;
    private double sum;
    private double lastMeasured = Double.NaN;

    /**
     * Creates a controller. The unit is the one of your measured value, for example meters.
     *
     * @param kP       power for each unit that is missing, 0 or more
     * @param kI       power that is added each second for each unit that is missing, 0 or more. Start with 0.
     * @param kD       power taken away for each unit per second of speed, 0 or more
     * @param maxFromI the most power the I part may add, 0 or more. It must be above 0 if you use {@code kI}.
     */
    public PidController(double kP, double kI, double kD, double maxFromI) {
        setGains(kP, kI, kD, maxFromI);
    }

    /**
     * Changes the numbers, for example while you tune. What the I part collected so far is forgotten.
     *
     * @param kP       power for each unit that is missing, 0 or more
     * @param kI       power that is added each second for each unit that is missing, 0 or more
     * @param kD       power taken away for each unit per second of speed, 0 or more
     * @param maxFromI the most power the I part may add, 0 or more. It must be above 0 if you use {@code kI}.
     */
    public void setGains(double kP, double kI, double kD, double maxFromI) {
        if (!isUsable(kP) || !isUsable(kI) || !isUsable(kD) || !isUsable(maxFromI)) {
            throw new IllegalArgumentException("Every PID number must be 0 or more, got "
                    + kP + ", " + kI + ", " + kD + ", " + maxFromI);
        }
        if (kI > 0.0 && maxFromI == 0.0) {
            throw new IllegalArgumentException("kI does nothing while maxFromI is 0");
        }
        this.kP = kP;
        this.kI = kI;
        this.kD = kD;
        this.maxFromI = maxFromI;
        sum = 0.0;
    }

    /** Forgets the past: what the I part collected and the last measured value. */
    public void reset() {
        sum = 0.0;
        lastMeasured = Double.NaN;
    }

    /**
     * Works out the power. Call it once per loop.
     *
     * @param wanted    where you want to be
     * @param measured  where you are, in the same unit
     * @param dtSeconds time since the last loop in seconds. With 0 the I and D parts wait for the next loop.
     * @return power, not limited to 1; 0 if a value is not a number
     */
    public double calculate(double wanted, double measured, double dtSeconds) {
        double error = wanted - measured;
        if (Double.isNaN(error) || Double.isInfinite(error)) {
            return 0.0;
        }
        double speed = 0.0;
        if (dtSeconds > 0.0 && !Double.isInfinite(dtSeconds)) {
            if (!Double.isNaN(lastMeasured)) {
                speed = (measured - lastMeasured) / dtSeconds;
            }
            lastMeasured = measured;
            sum = MathUtil.clamp(sum + kI * error * dtSeconds, -maxFromI, maxFromI);
        }
        double power = kP * error + sum - kD * speed;
        return Double.isNaN(power) || Double.isInfinite(power) ? 0.0 : power;
    }

    private static boolean isUsable(double value) {
        return value >= 0.0 && !Double.isInfinite(value);
    }
}
