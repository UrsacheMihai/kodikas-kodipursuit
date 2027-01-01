package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.math.ChassisSpeeds;

/**
 * A drive with wheels or tracks on the left and on the right, and nothing that can push sideways.
 *
 * <p>It uses two speeds you measure with your robot at full power: forward and turning. When one side
 * would need more than full power, both sides are slowed down together, so the robot keeps to the same
 * curve. Follow paths with {@link org.kodikas.ftclib.pursuit.TankFollower}, because the other follower
 * needs a robot that can move sideways.</p>
 *
 * <p>Positive power must roll every wheel forward. Running the drive allocates {@code 0 bytes/tick}.</p>
 */
public final class TankDrive implements Drive {
    private final WheelMixer wheels;

    /**
     * Creates the drive with any number of motors on each side.
     *
     * @param id           subsystem number from 0 to 15, different from every other subsystem
     * @param forwardSpeed measured top speed forward in m/s
     * @param turnSpeed    measured top turning speed in rad/s
     * @param left         all motors on the left
     * @param right        all motors on the right
     */
    public TankDrive(int id, double forwardSpeed, double turnSpeed, CachedMotor[] left, CachedMotor[] right) {
        if (!(WheelMixer.isUsable(forwardSpeed) && WheelMixer.isUsable(turnSpeed))) {
            throw new IllegalArgumentException("The two top speeds must be greater than zero, got "
                    + forwardSpeed + " and " + turnSpeed);
        }
        if (left.length == 0 || right.length == 0) {
            throw new IllegalArgumentException("Each side needs at least one motor");
        }
        int count = left.length + right.length;
        CachedMotor[] motors = new CachedMotor[count];
        double[] perForward = new double[count];
        double[] perTurn = new double[count];
        double[] topSpeeds = new double[count];
        for (int i = 0; i < count; i++) {
            boolean isLeft = i < left.length;
            motors[i] = isLeft ? left[i] : right[i - left.length];
            topSpeeds[i] = forwardSpeed;
            perForward[i] = 1.0 / forwardSpeed;
            perTurn[i] = (isLeft ? -1.0 : 1.0) / turnSpeed;
        }
        wheels = new WheelMixer(id, motors, perForward, new double[count], perTurn, topSpeeds);
    }

    /**
     * Returns the subsystem number you chose.
     *
     * @return number from 0 to 15
     */
    @Override
    public int subsystemId() {
        return wheels.id;
    }

    /**
     * Sets the wanted speed. It stays until the next call. The values are copied. The sideways speed
     * {@code vy} is ignored. If one of the other two is not a number, all wheels are told to stop.
     *
     * @param robotSpeeds forward in m/s and turning left in rad/s
     */
    @Override
    public void setSpeeds(ChassisSpeeds robotSpeeds) {
        wheels.want(robotSpeeds.vx, 0.0, robotSpeeds.omega);
    }

    /**
     * Copies the wanted speed, for example for telemetry or a simulation. The sideways speed is always 0.
     *
     * @param target receives the last accepted speed
     */
    public void getSpeedsInto(ChassisSpeeds target) {
        target.copyFrom(wheels.wanted);
    }

    /**
     * Reads the encoders if {@link #correctWheelSpeeds} was called. The scheduler calls it once per loop, before
     * {@link #compute(double)}.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public void readSensors(double dtSeconds) {
        wheels.feedback.read();
    }

    /**
     * Works out the power of both sides. The scheduler calls it once per loop.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public void compute(double dtSeconds) {
        wheels.compute(dtSeconds);
    }

    /** Sends the powers to the motors. The scheduler calls it once per loop, after {@link #compute(double)}. */
    @Override
    public void writeActuators() {
        wheels.write();
    }

    /**
     * Lets the encoders of the motors help: a wheel that is too slow gets a little more power, and one that is
     * too fast a little less. It is off until you call this, for example in {@code onInit()}. Every motor needs
     * its encoder cable.
     *
     * <p>A correction is at most 0.25 of full power. A wheel that should stand still, or whose encoder shows
     * exactly 0, gets the same power as without this help. The drive also tells the measured speed to
     * {@link CachedMotor}, which then limits the current when the robot changes direction.</p>
     *
     * @param gain           how strongly it corrects, greater than 0 and at most 1; start with 0.3
     * @param ticksPerSecond encoder speed of a wheel at the top speed you measured: one number for all wheels, or
     *                       one for each, first all left motors, then all right ones
     */
    public void correctWheelSpeeds(double gain, double... ticksPerSecond) {
        wheels.feedback.turnOn(gain, ticksPerSecond);
    }

    /**
     * Returns how fast a wheel turned in this loop, to check the encoders.
     *
     * @param wheel number of the wheel from 0, first all left motors, then all right ones
     * @return 1 at top speed and negative when it rolls backward; {@code NaN} before
     *         {@link #correctWheelSpeeds} was called and the first loop ran
     */
    public double getWheelSpeed(int wheel) {
        return wheels.feedback.share(wheel);
    }

    /** Forgets the wanted speed and stops every motor at once, even if one of them reports an error. */
    @Override
    public void stop() {
        wheels.stop();
    }
}
