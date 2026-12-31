package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.HardwareDevice;

/** What every fake device answers in the same way. */
abstract class FakeDevice implements HardwareDevice {
    private final String fakeName;

    FakeDevice(String fakeName) {
        this.fakeName = fakeName;
    }

    /** An honest error is better than an invented value. */
    final UnsupportedOperationException cannot(String call) {
        return new UnsupportedOperationException(fakeName + " cannot do " + call);
    }

    static double positive(double value, String what) {
        if (!(value > 0.0) || Double.isInfinite(value)) {
            throw new IllegalArgumentException(what + " must be greater than 0, got " + value);
        }
        return value;
    }

    static double number(double value, String what) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException(what + " is not a number: " + value);
        }
        return value;
    }

    @Override
    public final Manufacturer getManufacturer() {
        return Manufacturer.Other;
    }

    @Override
    public final String getDeviceName() {
        return fakeName;
    }

    @Override
    public final String getConnectionInfo() {
        return fakeName + " in a test";
    }

    @Override
    public final int getVersion() {
        return 1;
    }

    @Override
    public void resetDeviceConfigurationForOpMode() {
    }

    @Override
    public final void close() {
    }
}
