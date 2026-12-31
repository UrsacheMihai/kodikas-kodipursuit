package org.kodikas.ftclib.drive;

import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.math.ChassisSpeeds;

/**
 * A drivetrain that is told how fast the robot should move. Write commands against this type, and they
 * work with every kind of drive.
 */
public interface Drive extends Subsystem {

    /**
     * Sets the wanted speed. It stays until the next call. The values are copied.
     *
     * @param robotSpeeds forward and left in m/s and turning left in rad/s, as seen from the robot
     */
    void setSpeeds(ChassisSpeeds robotSpeeds);

    /** Stops every motor at once. Call it in {@code onStop()}. */
    void stop();
}
