package org.kodikas.ftclib.mechanism;

import java.util.function.IntSupplier;
import org.kodikas.ftclib.hardware.CachedMotor;

/**
 * An arm that turns to an angle in radians and stays there. 0 is level and up is positive. It is hardest to hold
 * when it is level and needs nothing when it points straight up, so the power that carries it follows the angle.
 *
 * <p>At its lowest angle the arm must lie on something, because the motors rest there. The most power is 0.7 in
 * both directions until you call {@link #limitPower}.</p>
 */
public final class Arm extends PositionMechanism {
    private static final double MAX_POWER = 0.70;
    private static final double TOLERANCE_RAD = Math.toRadians(2.0);
    private static final double JAM_RAD = Math.toRadians(1.5);

    /**
     * Creates an arm. It must lie at its lowest angle now, and its motors must already be configured.
     *
     * @param id             subsystem number from 0 to 15 that nothing else uses
     * @param encoder        reads the encoder, for example {@code motor::getCurrentPosition}
     * @param ticksPerRadian encoder ticks for one radian of the arm. Negative if the encoder counts down on the
     *                       way up.
     * @param lowestRad      angle at which the arm lies on its stop, often below 0
     * @param highestRad     highest target, a little before the mechanical end
     * @param levelPower     power that just carries the arm when it is level, from 0 to 0.5
     * @param pid            corrects the rest, with radians as its unit. Do not share it with something else.
     * @param motors         every motor of the arm. They all get the same power, and positive must lift.
     */
    public Arm(int id, IntSupplier encoder, double ticksPerRadian, double lowestRad, double highestRad,
            double levelPower, PidController pid, CachedMotor... motors) {
        super(id, encoder, ticksPerRadian, lowestRad, highestRad, levelPower, pid, motors,
                MAX_POWER, MAX_POWER, TOLERANCE_RAD, JAM_RAD);
    }

    @Override
    double powerToHold(double position) {
        return holdPower * Math.cos(position);
    }
}
