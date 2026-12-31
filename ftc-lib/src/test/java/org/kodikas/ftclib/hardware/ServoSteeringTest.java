package org.kodikas.ftclib.hardware;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.AnalogInput;
import com.qualcomm.robotcore.hardware.CRServo;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ServoSteeringTest {
    private static final double HIGHEST = 3.3;

    private final List<Double> sent = new ArrayList<>();
    private boolean refuses;
    private double volts;
    private double highest = HIGHEST;

    private final CRServo servo = (CRServo) Proxy.newProxyInstance(CRServo.class.getClassLoader(),
            new Class<?>[] {CRServo.class}, (proxy, method, args) -> {
                if (method.getName().equals("setPower")) {
                    if (refuses) {
                        throw new IllegalStateException("servo");
                    }
                    sent.add((Double) args[0]);
                }
                return null;
            });
    private final AnalogInput sensor = new AnalogInput(null, 0) {
        @Override
        public double getVoltage() {
            return volts;
        }

        @Override
        public double getMaxVoltage() {
            return highest;
        }
    };

    private static double turns(double part) {
        return part * HIGHEST;
    }

    @Test
    public void theAngleCountsFromForward() {
        volts = turns(0.30);
        double forward = new ServoSteering(servo, sensor, false, 0.0).readAngleRad();
        ServoSteering steering = new ServoSteering(servo, sensor, false, forward);
        assertEquals(0.0, steering.readAngleRad(), 1e-12);
        volts = turns(0.55);
        assertEquals(Math.PI / 2, steering.readAngleRad(), 1e-12);
        volts = turns(0.05);
        assertEquals(-Math.PI / 2, steering.readAngleRad(), 1e-12);
        volts = turns(0.95);
        assertEquals("over the end of the sensor", 2.0 * Math.PI * 0.65 - 2.0 * Math.PI, steering.readAngleRad(), 1e-12);
    }

    @Test
    public void aSensorCanCountTheOtherWay() {
        volts = turns(0.30);
        double forward = new ServoSteering(servo, sensor, true, 0.0).readAngleRad();
        ServoSteering steering = new ServoSteering(servo, sensor, true, forward);
        assertEquals(0.0, steering.readAngleRad(), 1e-12);
        volts = turns(0.05);
        assertEquals(Math.PI / 2, steering.readAngleRad(), 1e-12);
    }

    @Test
    public void aVoltageThatMakesNoSenseIsNotAnAngle() {
        ServoSteering steering = new ServoSteering(servo, sensor, false, 0.0);
        volts = Double.NaN;
        assertTrue(Double.isNaN(steering.readAngleRad()));
        volts = 1.0;
        highest = 0.0;
        assertTrue(Double.isNaN(steering.readAngleRad()));
    }

    @Test
    public void onlyRealChangesAreSentAndAStopAlways() {
        ServoSteering steering = new ServoSteering(servo, sensor, false, 0.0);
        steering.setPower(0.0);
        steering.setPower(0.0);
        steering.setPower(0.5);
        steering.setPower(0.502);
        steering.setPower(0.51);
        steering.setPower(3.0);
        steering.setPower(0.004);
        steering.setPower(0.0);
        steering.setPower(-0.2);
        steering.setPower(Double.NaN);
        steering.setPower(0.3);
        steering.setPower(Double.POSITIVE_INFINITY);
        assertEquals(java.util.Arrays.asList(0.0, 0.5, 0.51, 1.0, 0.004, 0.0, -0.2, 0.0, 0.3, 0.0), sent);
    }

    @Test
    public void aRefusedPowerIsSentAgain() {
        ServoSteering steering = new ServoSteering(servo, sensor, false, 0.0);
        steering.setPower(0.5);
        refuses = true;
        assertThrows(IllegalStateException.class, () -> steering.setPower(0.0));
        refuses = false;
        steering.setPower(0.0);
        assertEquals(java.util.Arrays.asList(0.5, 0.0), sent);
    }

    @Test
    public void mistakesInTheSetupAreNamed() {
        assertThrows(IllegalArgumentException.class, () -> new ServoSteering(null, sensor, false, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new ServoSteering(servo, null, false, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new ServoSteering(servo, sensor, false, Double.NaN));
    }
}
