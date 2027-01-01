package org.kodikas.ftclib.drive;


import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.math.MathUtil;

/** Compares what every wheel should do with what its encoder says, and changes the power a little. */
final class WheelFeedback {
    /** A wrong encoder must never take over the robot. */
    private static final double MAX_CORRECTION = 0.25;

    private final CachedMotor[] motors;
    private final double[] topMetersPerSecond;
    private final double[] topTicksPerSecond;
    /** Speed of every wheel, 1 is top speed. */
    private final double[] measured;
    private double gain;

    WheelFeedback(CachedMotor[] motors, double[] topMetersPerSecond) {
        this.motors = motors;
        this.topMetersPerSecond = topMetersPerSecond;
        topTicksPerSecond = new double[motors.length];
        measured = new double[motors.length];
        forget();
    }

    void turnOn(double wantedGain, double[] ticksPerSecond) {
        if (!(wantedGain > 0.0 && wantedGain <= 1.0)) {
            throw new IllegalArgumentException("The gain must be greater than 0 and at most 1, got " + wantedGain);
        }
        if (ticksPerSecond.length != 1 && ticksPerSecond.length != motors.length) {
            throw new IllegalArgumentException("Give one encoder speed for all wheels or " + motors.length
                    + " of them, got " + ticksPerSecond.length);
        }
        for (double ticks : ticksPerSecond) {
            if (!WheelMixer.isUsable(ticks)) {
                throw new IllegalArgumentException("The encoder speed must be greater than zero, got " + ticks);
            }
        }
        for (int i = 0; i < motors.length; i++) {
            topTicksPerSecond[i] = ticksPerSecond[ticksPerSecond.length == 1 ? 0 : i];
        }
        gain = wantedGain;
        forget();
    }

    private void forget() {
        for (int i = 0; i < measured.length; i++) {
            measured[i] = Double.NaN;
        }
    }

    double share(int wheel) {
        if (wheel < 0 || wheel >= measured.length) {
            throw new IllegalArgumentException("The wheel must be from 0 to " + (measured.length - 1)
                    + ", got " + wheel);
        }
        return measured[wheel];
    }

    void read() {
        if (gain == 0.0) {
            return;
        }
        for (int i = 0; i < motors.length; i++) {
            double share = motors[i].readTicksPerSecond() / topTicksPerSecond[i];
            measured[i] = Double.isInfinite(share) ? Double.NaN : share;
            motors[i].setMeasuredWheelSpeedMPerS(measured[i] * topMetersPerSecond[i]);
        }
    }

    /** Changes the powers the motors were just given. No wheel gets more than full power, and the ratio stays. */
    void correct() {
        if (gain == 0.0) {
            return;
        }
        double largest = 1.0;
        for (int i = 0; i < motors.length; i++) {
            largest = Math.max(largest, Math.abs(corrected(i)));
        }
        for (int i = 0; i < motors.length; i++) {
            motors[i].setTargetPower(corrected(i) / largest);
        }
    }

    private double corrected(int wheel) {
        double wanted = motors[wheel].getTargetPower();
        // Exactly 0 is a wheel that has not started yet, or a loose cable.
        if (wanted == 0.0 || measured[wheel] == 0.0 || Double.isNaN(measured[wheel])) {
            return wanted;
        }
        return wanted + MathUtil.clamp(gain * (wanted - measured[wheel]), -MAX_CORRECTION, MAX_CORRECTION);
    }
}
