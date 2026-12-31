package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.DistanceSensor;
import java.util.function.DoubleSupplier;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;

/** A distance sensor for tests on a PC. The test says what is in front of it. Create it with {@link FakeRobot}. */
public final class FakeDistanceSensor {
    private final double farthest;
    private final DistanceSensor device = new Device();
    private DoubleSupplier meters = () -> Double.NaN;
    private boolean unplugged;

    FakeDistanceSensor(double farthestMeters) {
        farthest = FakeDevice.positive(farthestMeters, "The farthest distance");
    }

    /** Returns the sensor as your robot code sees it. */
    public DistanceSensor device() {
        return device;
    }

    /**
     * Puts something in front of the sensor.
     *
     * @param meters distance, at least 0. Farther than the sensor can measure means that it sees nothing.
     */
    public void setMeters(double meters) {
        if (!(meters >= 0.0)) {
            throw new IllegalArgumentException("The distance must be at least 0, got " + meters);
        }
        this.meters = () -> meters;
    }

    /**
     * Lets the distance follow something else, for example how far a fake motor has turned.
     *
     * @param meters asked at every reading; below 0 or not a number means that the sensor sees nothing
     */
    public void setMeters(DoubleSupplier meters) {
        if (meters == null) {
            throw new IllegalArgumentException("The distance is missing");
        }
        this.meters = meters;
    }

    /**
     * Pulls the cable out or plugs it in again. Without a cable the code reads
     * {@code DistanceSensor.distanceOutOfRange}.
     *
     * @param unplugged true to pull it out
     */
    public void setUnplugged(boolean unplugged) {
        this.unplugged = unplugged;
    }

    private final class Device extends FakeDevice implements DistanceSensor {
        Device() {
            super("FakeDistanceSensor");
        }

        @Override
        public double getDistance(DistanceUnit unit) {
            double now = meters.getAsDouble();
            return !unplugged && now >= 0.0 && now <= farthest ? unit.fromMeters(now) : distanceOutOfRange;
        }
    }
}
