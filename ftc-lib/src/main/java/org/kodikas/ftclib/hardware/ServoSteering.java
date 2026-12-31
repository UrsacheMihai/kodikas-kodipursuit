package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.AnalogInput;
import com.qualcomm.robotcore.hardware.CRServo;
import org.kodikas.ftclib.drive.SwerveSteering;
import org.kodikas.ftclib.math.MathUtil;

/**
 * Steering of a swerve wheel with a continuous servo and an analog sensor that knows its angle after switching
 * on. The sensor must turn exactly once when the wheel turns once.
 *
 * <p>Set the direction of the servo so that positive power turns the wheel left as seen from above. Small
 * changes of the power are not sent, which keeps the loop fast. Allocates {@code 0 bytes/tick}.</p>
 */
public final class ServoSteering implements SwerveSteering {
    private static final double WRITE_DEADBAND = 0.005;

    private final CRServo servo;
    private final AnalogInput sensor;
    private final boolean sensorReversed;
    private final double forwardAngleRad;
    private double lastPower = Double.NaN;

    /**
     * Connects a servo and its sensor.
     *
     * @param servo           continuous servo that turns the wheel
     * @param sensor          analog sensor on the wheel, 0 V to the highest voltage for one whole turn
     * @param sensorReversed  true if the angle gets smaller when the wheel turns left
     * @param forwardAngleRad what {@link #readAngleRad()} returned with 0 here, while the wheel pointed straight
     *                        forward
     */
    public ServoSteering(CRServo servo, AnalogInput sensor, boolean sensorReversed, double forwardAngleRad) {
        if (servo == null || sensor == null) {
            throw new IllegalArgumentException("The steering needs a servo and a sensor");
        }
        if (Double.isNaN(forwardAngleRad) || Double.isInfinite(forwardAngleRad)) {
            throw new IllegalArgumentException("The forward angle is not a number: " + forwardAngleRad);
        }
        this.servo = servo;
        this.sensor = sensor;
        this.sensorReversed = sensorReversed;
        this.forwardAngleRad = forwardAngleRad;
    }

    /**
     * Reads the direction of the wheel.
     *
     * @return angle from -π to π, 0 is forward and left is positive; {@code NaN} if the voltage makes no sense
     */
    @Override
    public double readAngleRad() {
        double turns = sensor.getVoltage() / sensor.getMaxVoltage();
        if (Double.isNaN(turns) || Double.isInfinite(turns)) {
            return Double.NaN;
        }
        double angle = 2.0 * Math.PI * turns;
        return MathUtil.wrapAngleRad((sensorReversed ? -angle : angle) - forwardAngleRad);
    }

    /**
     * Turns the wheel. A stop is always sent, and a power that is not a number is a stop too.
     *
     * @param power from -1 to 1; positive turns the wheel left
     */
    @Override
    public void setPower(double power) {
        double wanted = Double.isFinite(power) ? MathUtil.clamp(power, -1.0, 1.0) : 0.0;
        if (wanted == lastPower || wanted != 0.0 && Math.abs(wanted - lastPower) < WRITE_DEADBAND) {
            return;
        }
        // If sending fails, the next call must try again.
        lastPower = Double.NaN;
        servo.setPower(wanted);
        lastPower = wanted;
    }
}
