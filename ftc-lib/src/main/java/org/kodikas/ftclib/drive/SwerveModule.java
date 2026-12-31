package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.math.MathUtil;

/** One wheel of a {@link SwerveDrive}: where it sits, the motor that rolls it and the steering that turns it. */
public final class SwerveModule {
    /** A wheel only changes between rolling forward and backward when it is this much better, so it cannot hesitate. */
    private static final double SWITCH_RAD = Math.toRadians(95.0);
    private static final double CLOSE_ENOUGH_RAD = Math.toRadians(0.5);

    final double forwardMeters;
    final double leftMeters;
    final CachedMotor motor;
    final SwerveSteering steering;
    private final double gain;
    private final double frictionPower;

    /** Wanted speed of this wheel over the floor, as seen from the robot. */
    double vx;
    double vy;
    private double angle = Double.NaN;
    private double goal = Double.NaN;
    private boolean backwards;
    private double steeringPower;

    /**
     * Describes one wheel.
     *
     * @param forwardMeters how far the wheel sits in front of the point the robot turns around, in meters.
     *                      Behind it is negative.
     * @param leftMeters    how far it sits to the left of that point, in meters. To the right is negative.
     * @param motor         motor that rolls the wheel
     * @param steering      steering that turns the wheel
     * @param steeringGain  steering power for each radian that is missing, greater than 0. Start with 0.5.
     * @param frictionPower steering power that is just too small to turn the wheel, from 0 to 0.5. It is added
     *                      whenever the wheel has to turn. Start with 0.
     */
    public SwerveModule(double forwardMeters, double leftMeters, CachedMotor motor, SwerveSteering steering,
            double steeringGain, double frictionPower) {
        if (Double.isNaN(forwardMeters + leftMeters) || Double.isInfinite(forwardMeters + leftMeters)) {
            throw new IllegalArgumentException("The place of the wheel is not a number: "
                    + forwardMeters + ", " + leftMeters);
        }
        if (motor == null || steering == null) {
            throw new IllegalArgumentException("Every swerve wheel needs a motor and a steering");
        }
        if (!WheelMixer.isUsable(steeringGain)) {
            throw new IllegalArgumentException("The steering gain must be greater than zero, got " + steeringGain);
        }
        if (!(frictionPower >= 0.0 && frictionPower <= 0.5)) {
            throw new IllegalArgumentException("The friction power must be from 0 to 0.5, got " + frictionPower);
        }
        this.forwardMeters = forwardMeters;
        this.leftMeters = leftMeters;
        this.motor = motor;
        this.steering = steering;
        this.gain = steeringGain;
        this.frictionPower = frictionPower;
    }

    /**
     * Returns where the wheel points, for example for telemetry while you set up the sensors.
     *
     * @return angle from the last loop in radians, 0 is forward and left is positive; {@code NaN} before the
     *         first loop or if the sensor failed
     */
    public double getAngleRad() {
        return angle;
    }

    void read() {
        double now = steering.readAngleRad();
        angle = Double.isInfinite(now) ? Double.NaN : now;
    }

    /** Works out both powers. Below stillSpeed the wheel does not roll and keeps its direction. */
    void compute(double powerPerSpeed, double stillSpeed) {
        double speed = Math.hypot(vx, vy);
        if (speed >= stillSpeed) {
            goal = Math.atan2(vy, vx);
        } else {
            speed = 0.0;
        }
        double error = MathUtil.wrapAngleRad(goal + (backwards ? Math.PI : 0.0) - angle);
        if (Double.isNaN(error)) {
            steeringPower = 0.0;
            motor.setTargetPower(0.0);
            return;
        }
        if (Math.abs(error) > SWITCH_RAD) {
            backwards = !backwards;
            error = MathUtil.wrapAngleRad(error + Math.PI);
        }
        steeringPower = Math.abs(error) < CLOSE_ENOUGH_RAD ? 0.0
                : MathUtil.clamp(gain * error + Math.copySign(frictionPower, error), -1.0, 1.0);
        // A wheel that does not point the right way yet would push the robot aside.
        double push = speed * powerPerSpeed * Math.max(0.0, Math.cos(error));
        motor.setTargetPower(backwards ? -push : push);
    }

    void steer() {
        steering.setPower(steeringPower);
    }

    void forget() {
        vx = 0.0;
        vy = 0.0;
        goal = Double.NaN;
        steeringPower = 0.0;
    }
}
