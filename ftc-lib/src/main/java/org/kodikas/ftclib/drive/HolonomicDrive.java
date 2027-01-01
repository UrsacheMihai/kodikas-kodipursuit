package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.math.ChassisSpeeds;

/**
 * A drive that can move forward, sideways and turn at the same time: mecanum, X-drive or H-drive.
 *
 * <p>Instead of wheel sizes and gear ratios it uses three speeds you measure with your robot at full
 * power: forward, sideways and turning. When a wheel would need more than full power, all wheels are
 * slowed down together, so the robot keeps its direction.</p>
 *
 * <p>Positive power must roll every wheel so that it helps to push the robot forward. For the middle
 * wheel of an H-drive it must push the robot to the left. Running the drive allocates
 * {@code 0 bytes/tick}.</p>
 */
public final class HolonomicDrive implements Drive {
    /** A wheel turned by 45° rolls this much of the way the robot drives. The rest is done by its rollers. */
    private static final double X_WHEEL_SHARE = Math.sqrt(0.5);

    private final WheelMixer wheels;

    private HolonomicDrive(int id, CachedMotor[] motors,
            double[] perForward, double[] perLeft, double[] perTurn, double[] topSpeeds) {
        wheels = new WheelMixer(id, motors, perForward, perLeft, perTurn, topSpeeds);
    }

    /**
     * Four mecanum wheels whose rollers form an X when you look from above.
     *
     * @param id            subsystem number from 0 to 15, different from every other subsystem
     * @param forwardSpeed  measured top speed forward in m/s
     * @param sidewaysSpeed measured top speed sideways in m/s, usually lower than forward
     * @param turnSpeed     measured top turning speed in rad/s
     * @param frontLeft     front left motor
     * @param frontRight    front right motor
     * @param backLeft      back left motor
     * @param backRight     back right motor
     * @return the drive
     */
    public static HolonomicDrive mecanum(int id,
            double forwardSpeed, double sidewaysSpeed, double turnSpeed,
            CachedMotor frontLeft, CachedMotor frontRight,
            CachedMotor backLeft, CachedMotor backRight) {
        return fourWheels(id, forwardSpeed, sidewaysSpeed, turnSpeed, 1.0,
                frontLeft, frontRight, backLeft, backRight);
    }

    /**
     * Four omni wheels in the corners, each turned by 45°, so that they form a circle around the robot.
     *
     * @param id            subsystem number from 0 to 15, different from every other subsystem
     * @param forwardSpeed  measured top speed forward in m/s
     * @param sidewaysSpeed measured top speed sideways in m/s, usually the same as forward
     * @param turnSpeed     measured top turning speed in rad/s
     * @param frontLeft     front left motor
     * @param frontRight    front right motor
     * @param backLeft      back left motor
     * @param backRight     back right motor
     * @return the drive
     */
    public static HolonomicDrive xDrive(int id,
            double forwardSpeed, double sidewaysSpeed, double turnSpeed,
            CachedMotor frontLeft, CachedMotor frontRight,
            CachedMotor backLeft, CachedMotor backRight) {
        return fourWheels(id, forwardSpeed, sidewaysSpeed, turnSpeed, X_WHEEL_SHARE,
                frontLeft, frontRight, backLeft, backRight);
    }

    /**
     * Omni wheels on the left and on the right, and one more across for driving sideways. A side with
     * two motors needs both of them on one gear train or cable, or use
     * {@link #hDrive(int, double, double, double, double, CachedMotor, CachedMotor, CachedMotor, CachedMotor, CachedMotor)}.
     *
     * @param id                       subsystem number from 0 to 15, different from every other subsystem
     * @param forwardSpeed             measured top speed forward in m/s
     * @param sidewaysSpeed            measured top speed sideways in m/s, with the middle wheel alone
     * @param turnSpeed                measured top turning speed in rad/s
     * @param centerWheelForwardMeters how far the middle wheel sits in front of the point the robot turns
     *                                 around, in meters. Behind it is negative.
     * @param left                     left motor
     * @param right                    right motor
     * @param center                   motor of the middle wheel; positive power pushes the robot left
     * @return the drive
     */
    public static HolonomicDrive hDrive(int id,
            double forwardSpeed, double sidewaysSpeed, double turnSpeed, double centerWheelForwardMeters,
            CachedMotor left, CachedMotor right, CachedMotor center) {
        checkSpeeds(forwardSpeed, sidewaysSpeed, turnSpeed);
        double f = 1.0 / forwardSpeed;
        double s = 1.0 / sidewaysSpeed;
        double t = 1.0 / turnSpeed;
        return new HolonomicDrive(id, new CachedMotor[] {left, right, center},
                new double[] {f, f, 0.0}, new double[] {0.0, 0.0, s},
                new double[] {-t, t, centerTurn(centerWheelForwardMeters, s)},
                new double[] {forwardSpeed, forwardSpeed, sidewaysSpeed});
    }

    /**
     * An H-drive with two motors on each side.
     *
     * @param id                       subsystem number from 0 to 15, different from every other subsystem
     * @param forwardSpeed             measured top speed forward in m/s
     * @param sidewaysSpeed            measured top speed sideways in m/s, with the middle wheel alone
     * @param turnSpeed                measured top turning speed in rad/s
     * @param centerWheelForwardMeters how far the middle wheel sits in front of the point the robot turns
     *                                 around, in meters. Behind it is negative.
     * @param frontLeft                front left motor
     * @param frontRight               front right motor
     * @param backLeft                 back left motor
     * @param backRight                back right motor
     * @param center                   motor of the middle wheel; positive power pushes the robot left
     * @return the drive
     */
    public static HolonomicDrive hDrive(int id,
            double forwardSpeed, double sidewaysSpeed, double turnSpeed, double centerWheelForwardMeters,
            CachedMotor frontLeft, CachedMotor frontRight,
            CachedMotor backLeft, CachedMotor backRight, CachedMotor center) {
        checkSpeeds(forwardSpeed, sidewaysSpeed, turnSpeed);
        double f = 1.0 / forwardSpeed;
        double s = 1.0 / sidewaysSpeed;
        double t = 1.0 / turnSpeed;
        return new HolonomicDrive(id, new CachedMotor[] {frontLeft, frontRight, backLeft, backRight, center},
                new double[] {f, f, f, f, 0.0}, new double[] {0.0, 0.0, 0.0, 0.0, s},
                new double[] {-t, t, -t, t, centerTurn(centerWheelForwardMeters, s)},
                new double[] {forwardSpeed, forwardSpeed, forwardSpeed, forwardSpeed, sidewaysSpeed});
    }

    private static HolonomicDrive fourWheels(int id, double forwardSpeed, double sidewaysSpeed, double turnSpeed,
            double wheelShare,
            CachedMotor frontLeft, CachedMotor frontRight, CachedMotor backLeft, CachedMotor backRight) {
        checkSpeeds(forwardSpeed, sidewaysSpeed, turnSpeed);
        double f = 1.0 / forwardSpeed;
        double s = 1.0 / sidewaysSpeed;
        double t = 1.0 / turnSpeed;
        double top = wheelShare * forwardSpeed;
        return new HolonomicDrive(id, new CachedMotor[] {frontLeft, frontRight, backLeft, backRight},
                new double[] {f, f, f, f}, new double[] {-s, s, s, -s}, new double[] {-t, t, -t, t},
                new double[] {top, top, top, top});
    }

    private static void checkSpeeds(double forward, double sideways, double turn) {
        if (!(WheelMixer.isUsable(forward) && WheelMixer.isUsable(sideways) && WheelMixer.isUsable(turn))) {
            throw new IllegalArgumentException("The three top speeds must be greater than zero, got "
                    + forward + ", " + sideways + " and " + turn);
        }
    }

    /** Turning moves a middle wheel that is not at the turning point sideways, and it has to keep up. */
    private static double centerTurn(double forwardMeters, double perSideways) {
        double perTurn = forwardMeters * perSideways;
        if (Double.isNaN(perTurn) || Double.isInfinite(perTurn)) {
            throw new IllegalArgumentException("The place of the middle wheel is not a number: " + forwardMeters);
        }
        return perTurn;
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
     * Sets the wanted speed. It stays until the next call. The values are copied. If one of them is not a
     * number, all wheels are told to stop.
     *
     * @param robotSpeeds forward and left in m/s and turning left in rad/s, as seen from the robot
     */
    @Override
    public void setSpeeds(ChassisSpeeds robotSpeeds) {
        wheels.want(robotSpeeds.vx, robotSpeeds.vy, robotSpeeds.omega);
    }

    /**
     * Copies the wanted speed, for example for telemetry or a simulation.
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
     * Works out the power of every wheel. The scheduler calls it once per loop.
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
     *                       one for each, in the order you gave the motors
     */
    public void correctWheelSpeeds(double gain, double... ticksPerSecond) {
        wheels.feedback.turnOn(gain, ticksPerSecond);
    }

    /**
     * Returns how fast a wheel turned in this loop, to check the encoders.
     *
     * @param wheel number of the wheel from 0, in the order you gave the motors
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
