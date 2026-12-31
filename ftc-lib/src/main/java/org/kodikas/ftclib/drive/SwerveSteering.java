package org.kodikas.ftclib.drive;

/**
 * Turns one swerve wheel to the left and to the right and knows where it points. The wheel must be able to
 * turn round and round without an end.
 *
 * <p>{@link org.kodikas.ftclib.hardware.ServoSteering} is ready for a continuous servo with an analog
 * sensor. For anything else, for example a motor, write a small class with these two methods.</p>
 */
public interface SwerveSteering {

    /**
     * Reads the direction of the wheel. Called once per loop.
     *
     * @return 0 when positive drive power would roll the robot straight forward, growing when the wheel turns
     *         left as seen from above, in radians. Full turns do not matter. {@code NaN} if the sensor failed.
     */
    double readAngleRad();

    /**
     * Turns the wheel. Called once per loop.
     *
     * @param power from -1 to 1; positive turns the wheel left as seen from above
     */
    void setPower(double power);
}
