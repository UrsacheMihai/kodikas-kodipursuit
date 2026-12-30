package org.kodikas.ftclib.hardware;

/** Attempts every motor's zero-power write before retrying any rejected stop writes. */
public final class MotorShutdown {
    private MotorShutdown() {
    }

    /**
     * Queues zero for every supplied motor and retries rejected writes once. Zero bypasses
     * voltage compensation and slew limiting. An unresolved failure is reported after all
     * motors have had a chance to stop, with any additional failures suppressed.
     */
    public static void stopAll(CachedMotor... motors) {
        boolean retryNeeded = false;
        for (CachedMotor motor : motors) {
            if (motor != null) {
                motor.setTargetPower(0.0);
                try {
                    motor.flush(0.0, null);
                } catch (RuntimeException rejectedWrite) {
                    retryNeeded = true;
                }
            }
        }
        if (!retryNeeded) {
            return;
        }

        RuntimeException failure = null;
        for (CachedMotor motor : motors) {
            if (motor != null) {
                try {
                    // Confirmed zero writes deduplicate. Unconfirmed writes always retry.
                    motor.flush(0.0, null);
                } catch (RuntimeException rejectedWrite) {
                    if (failure == null) {
                        failure = rejectedWrite;
                    } else if (failure != rejectedWrite) {
                        failure.addSuppressed(rejectedWrite);
                    }
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
