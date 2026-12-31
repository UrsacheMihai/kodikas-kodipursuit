package org.kodikas.ftclib.mechanism;

import java.util.function.IntSupplier;
import org.kodikas.ftclib.hardware.CachedMotor;

/**
 * A lift that goes to a height in meters and stays there. It weighs the same at every height, so one constant
 * power carries it and the {@link PidController} only corrects the rest.
 *
 * <p>At the bottom the motors rest. The most power is 1.0 up and 0.4 down until you call
 * {@link #limitPower}.</p>
 */
public final class Lift extends PositionMechanism {
    private static final double MAX_UP = 1.0;
    private static final double MAX_DOWN = 0.40;
    private static final double TOLERANCE_METERS = 0.01;
    private static final double JAM_METERS = 0.008;

    /**
     * Creates a lift. It must be all the way down now, and its motors must already be configured.
     *
     * @param id            subsystem number from 0 to 15 that nothing else uses
     * @param encoder       reads the encoder, for example {@code motor::getCurrentPosition}
     * @param ticksPerMeter encoder ticks for one meter up. Negative if the encoder counts down on the way up.
     * @param highestMeters highest target, a little below the mechanical end
     * @param holdPower     power that just carries the weight, from 0 to 0.5
     * @param pid           corrects the rest, with meters as its unit. Do not share it with something else.
     * @param motors        every motor of the lift. They all get the same power, and positive must lift.
     */
    public Lift(int id, IntSupplier encoder, double ticksPerMeter, double highestMeters, double holdPower,
            PidController pid, CachedMotor... motors) {
        super(id, encoder, ticksPerMeter, 0.0, highestMeters, holdPower, pid, motors,
                MAX_UP, MAX_DOWN, TOLERANCE_METERS, JAM_METERS);
    }

    @Override
    double powerToHold(double position) {
        return holdPower;
    }
}
