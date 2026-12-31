package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.MotorShutdown;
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
    private static final int LARGEST_SUBSYSTEM_ID = 15;

    private final int id;
    private final CachedMotor[] motors;
    private final double[] perForward;
    private final double[] perLeft;
    private final double[] perTurn;
    private final double[] powers;
    private final ChassisSpeeds wanted = new ChassisSpeeds();
    private double dt;

    private HolonomicDrive(int id, CachedMotor[] motors,
            double[] perForward, double[] perLeft, double[] perTurn) {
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
        this.id = id;
        this.motors = motors;
        this.perForward = perForward;
        this.perLeft = perLeft;
        this.perTurn = perTurn;
        this.powers = new double[motors.length];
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
        return fourWheels(id, forwardSpeed, sidewaysSpeed, turnSpeed, frontLeft, frontRight, backLeft, backRight);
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
        return fourWheels(id, forwardSpeed, sidewaysSpeed, turnSpeed, frontLeft, frontRight, backLeft, backRight);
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
                new double[] {-t, t, centerTurn(centerWheelForwardMeters, s)});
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
                new double[] {-t, t, -t, t, centerTurn(centerWheelForwardMeters, s)});
    }

    private static HolonomicDrive fourWheels(int id, double forwardSpeed, double sidewaysSpeed, double turnSpeed,
            CachedMotor frontLeft, CachedMotor frontRight, CachedMotor backLeft, CachedMotor backRight) {
        checkSpeeds(forwardSpeed, sidewaysSpeed, turnSpeed);
        double f = 1.0 / forwardSpeed;
        double s = 1.0 / sidewaysSpeed;
        double t = 1.0 / turnSpeed;
        return new HolonomicDrive(id, new CachedMotor[] {frontLeft, frontRight, backLeft, backRight},
                new double[] {f, f, f, f}, new double[] {-s, s, s, -s}, new double[] {-t, t, -t, t});
    }

    private static void checkSpeeds(double forward, double sideways, double turn) {
        if (!(isUsable(forward) && isUsable(sideways) && isUsable(turn))) {
            throw new IllegalArgumentException("The three top speeds must be greater than zero, got "
                    + forward + ", " + sideways + " and " + turn);
        }
    }

    private static boolean isUsable(double topSpeed) {
        return topSpeed > 0.0 && !Double.isInfinite(topSpeed) && !Double.isInfinite(1.0 / topSpeed);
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
        return id;
    }

    /**
     * Sets the wanted speed. It stays until the next call. The values are copied. If one of them is not a
     * number, all wheels are told to stop.
     *
     * @param robotSpeeds forward and left in m/s and turning left in rad/s, as seen from the robot
     */
    @Override
    public void setSpeeds(ChassisSpeeds robotSpeeds) {
        double sum = robotSpeeds.vx + robotSpeeds.vy + robotSpeeds.omega;
        if (Double.isNaN(sum) || Double.isInfinite(sum)) {
            wanted.clear();
        } else {
            wanted.copyFrom(robotSpeeds);
        }
    }

    /**
     * Copies the wanted speed, for example for telemetry or a simulation.
     *
     * @param target receives the last accepted speed
     */
    public void getSpeedsInto(ChassisSpeeds target) {
        target.copyFrom(wanted);
    }

    /**
     * Works out the power of every wheel. The scheduler calls it once per loop.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public void compute(double dtSeconds) {
        dt = dtSeconds;
        double largest = 1.0;
        for (int i = 0; i < powers.length; i++) {
            powers[i] = perForward[i] * wanted.vx + perLeft[i] * wanted.vy + perTurn[i] * wanted.omega;
            largest = Math.max(largest, Math.abs(powers[i]));
        }
        for (int i = 0; i < powers.length; i++) {
            motors[i].setTargetPower(powers[i] / largest);
        }
    }

    /** Sends the powers to the motors. The scheduler calls it once per loop, after {@link #compute(double)}. */
    @Override
    public void writeActuators() {
        for (int i = 0; i < motors.length; i++) {
            motors[i].flush(dt);
        }
    }

    /** Forgets the wanted speed and stops every motor at once, even if one of them reports an error. */
    @Override
    public void stop() {
        wanted.clear();
        MotorShutdown.stopAll(motors);
    }
}
