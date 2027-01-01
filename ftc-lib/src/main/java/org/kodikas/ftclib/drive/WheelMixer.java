package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.math.ChassisSpeeds;

/** Turns a wanted robot speed into wheel powers. Every wheel has one factor for forward, left and turning. */
final class WheelMixer {
    private static final int LARGEST_SUBSYSTEM_ID = 15;

    final int id;
    final ChassisSpeeds wanted = new ChassisSpeeds();
    final WheelFeedback feedback;
    private final CachedMotor[] motors;
    private final double[] perForward;
    private final double[] perLeft;
    private final double[] perTurn;
    private final double[] powers;
    private double dt;

    /** The last list says how fast each wheel rolls over the floor in m/s when it shows its top encoder speed. */
    WheelMixer(int id, CachedMotor[] motors, double[] perForward, double[] perLeft, double[] perTurn,
            double[] topSpeeds) {
        check(id, motors);
        feedback = new WheelFeedback(motors, topSpeeds);
        this.id = id;
        this.motors = motors;
        this.perForward = perForward;
        this.perLeft = perLeft;
        this.perTurn = perTurn;
        this.powers = new double[motors.length];
    }

    static void check(int id, CachedMotor[] motors) {
        if (id < 0 || id > LARGEST_SUBSYSTEM_ID) {
            throw new IllegalArgumentException("The subsystem number must be from 0 to 15, got " + id);
        }
        for (int i = 0; i < motors.length; i++) {
            if (motors[i] == null) {
                throw new IllegalArgumentException("Motor " + (i + 1) + " of the drive is missing");
            }
            for (int j = 0; j < i; j++) {
                if (motors[i] == motors[j]) {
                    throw new IllegalArgumentException("Motors " + (j + 1) + " and " + (i + 1) + " are the same");
                }
            }
        }
    }

    static boolean isUsable(double topSpeed) {
        return topSpeed > 0.0 && !Double.isInfinite(topSpeed) && !Double.isInfinite(1.0 / topSpeed);
    }

    void want(double vx, double vy, double omega) {
        copyUsable(vx, vy, omega, wanted);
    }

    /** Copies a speed, or clears the target if one of the values is not a number. */
    static void copyUsable(double vx, double vy, double omega, ChassisSpeeds target) {
        double sum = vx + vy + omega;
        if (Double.isNaN(sum) || Double.isInfinite(sum)) {
            target.clear();
        } else {
            target.set(vx, vy, omega);
        }
    }

    void compute(double dtSeconds) {
        dt = dtSeconds;
        double largest = 1.0;
        for (int i = 0; i < powers.length; i++) {
            powers[i] = perForward[i] * wanted.vx + perLeft[i] * wanted.vy + perTurn[i] * wanted.omega;
            largest = Math.max(largest, Math.abs(powers[i]));
        }
        for (int i = 0; i < powers.length; i++) {
            powers[i] /= largest;
            motors[i].setTargetPower(powers[i]);
        }
        feedback.correct();
    }

    void write() {
        write(motors, dt);
    }

    // The battery is measured after compute(), so the room for its correction is kept here.
    static void write(CachedMotor[] motors, double dt) {
        double largest = 0.0;
        for (int i = 0; i < motors.length; i++) {
            largest = Math.max(largest, Math.abs(motors[i].getTargetPower()));
        }
        double scale = 1.0;
        for (int i = 0; i < motors.length; i++) {
            scale = Math.min(scale, motors[i].getGroupPowerScale(largest));
        }
        for (int i = 0; i < motors.length; i++) {
            double wantedPower = motors[i].getTargetPower();
            motors[i].setTargetPower(wantedPower * scale);
            motors[i].flush(dt);
            motors[i].setTargetPower(wantedPower);
        }
    }

    void stop() {
        wanted.clear();
        MotorShutdown.stopAll(motors);
    }
}
