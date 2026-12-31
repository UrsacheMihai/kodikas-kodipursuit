package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.math.ChassisSpeeds;

/**
 * A drive whose wheels are all turned into the direction they have to roll. It moves forward, sideways and
 * turns at the same time, equally fast in every direction.
 *
 * <p>A wheel never turns further than it has to: instead of turning half way round it rolls backwards. While
 * it still points the wrong way it pushes less. When a wheel would need more than full power, all wheels are
 * slowed down together, so the robot keeps its direction.</p>
 *
 * <p>This class was tested in simulation only, not on a robot. Running the drive allocates
 * {@code 0 bytes/tick}.</p>
 */
public final class SwerveDrive implements Drive {
    /** Below this part of the top speed a wheel stands still, so that tiny corrections do not turn it around. */
    private static final double STILL = 0.01;
    private static final double SAME_PLACE_METERS = 0.01;

    private final int id;
    private final double wheelSpeed;
    private final SwerveModule[] modules;
    private final CachedMotor[] motors;
    private final ChassisSpeeds wanted = new ChassisSpeeds();
    private double dt;

    /**
     * Creates the drive with two or more wheels, usually one in each corner.
     *
     * @param id         subsystem number from 0 to 15, different from every other subsystem
     * @param wheelSpeed measured top speed of the robot in m/s, driving straight at full power
     * @param modules    all wheels, in any order
     */
    public SwerveDrive(int id, double wheelSpeed, SwerveModule... modules) {
        if (!WheelMixer.isUsable(wheelSpeed)) {
            throw new IllegalArgumentException("The top speed must be greater than zero, got " + wheelSpeed);
        }
        this.modules = modules.clone();
        motors = new CachedMotor[modules.length];
        boolean apart = false;
        for (int i = 0; i < modules.length; i++) {
            if (modules[i] == null) {
                throw new IllegalArgumentException("Wheel " + (i + 1) + " of the drive is missing");
            }
            motors[i] = modules[i].motor;
            for (int j = 0; j < i; j++) {
                if (modules[i].steering == modules[j].steering) {
                    throw new IllegalArgumentException(
                            "Wheels " + (j + 1) + " and " + (i + 1) + " have the same steering");
                }
                apart |= Math.hypot(modules[i].forwardMeters - modules[j].forwardMeters,
                        modules[i].leftMeters - modules[j].leftMeters) > SAME_PLACE_METERS;
            }
        }
        if (!apart) {
            throw new IllegalArgumentException("A swerve drive needs at least two wheels in different places");
        }
        WheelMixer.check(id, motors);
        this.id = id;
        this.wheelSpeed = wheelSpeed;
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
        WheelMixer.copyUsable(robotSpeeds.vx, robotSpeeds.vy, robotSpeeds.omega, wanted);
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
     * Reads where every wheel points. The scheduler calls it once per loop, before {@link #compute(double)}.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public void readSensors(double dtSeconds) {
        for (int i = 0; i < modules.length; i++) {
            modules[i].read();
        }
    }

    /**
     * Works out direction and power of every wheel. The scheduler calls it once per loop. A wheel whose sensor
     * failed gets no power, and the others go on.
     *
     * @param dtSeconds time since the last loop in seconds
     */
    @Override
    public void compute(double dtSeconds) {
        dt = dtSeconds;
        double largest = wheelSpeed;
        for (int i = 0; i < modules.length; i++) {
            SwerveModule m = modules[i];
            m.vx = wanted.vx - wanted.omega * m.leftMeters;
            m.vy = wanted.vy + wanted.omega * m.forwardMeters;
            largest = Math.max(largest, Math.hypot(m.vx, m.vy));
        }
        for (int i = 0; i < modules.length; i++) {
            modules[i].compute(1.0 / largest, STILL * wheelSpeed);
        }
    }

    /** Sends all powers. The scheduler calls it once per loop, after {@link #compute(double)}. */
    @Override
    public void writeActuators() {
        WheelMixer.write(motors, dt);
        for (int i = 0; i < modules.length; i++) {
            modules[i].steer();
        }
    }

    /**
     * Forgets the wanted speed and stops every motor and every steering at once, even if one of them reports an
     * error. The wheels stay where they point.
     */
    @Override
    public void stop() {
        wanted.clear();
        RuntimeException failure = null;
        try {
            MotorShutdown.stopAll(motors);
        } catch (RuntimeException motorFailure) {
            failure = motorFailure;
        }
        for (SwerveModule module : modules) {
            module.forget();
            try {
                module.steering.setPower(0.0);
            } catch (RuntimeException steeringFailure) {
                if (failure == null) {
                    failure = steeringFailure;
                } else if (failure != steeringFailure) {
                    failure.addSuppressed(steeringFailure);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
