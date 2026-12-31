package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.HardwareDevice;
import com.qualcomm.robotcore.hardware.HardwareMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleConsumer;

/**
 * Motors, servos and sensors for tests on a PC. Time only passes when the test says so, so a test always gives
 * the same result.
 *
 * <p>Add the devices first. Then give {@link #hardwareMap()} to your OpMode, or give {@code device()} of one
 * device to the class you want to test. Use it in tests only, never on the robot.</p>
 */
public final class FakeRobot {
    private static final double NORMAL_LOOP_SECONDS = 0.02;
    private static final double LONGEST_SECONDS = 3600.0;

    private final HardwareMap hardwareMap = new PcHardwareMap();
    private final Set<String> names = new HashSet<>();
    private final List<FakeMotor> motors = new ArrayList<>();
    private final List<FakeServo> servos = new ArrayList<>();
    private double loopSeconds = NORMAL_LOOP_SECONDS;
    private double seconds;

    /** Creates a robot without any devices. */
    public FakeRobot() {
    }

    /**
     * Adds a motor with its encoder. Use one for a dead wheel too: move it with {@link FakeMotor#moveTo}.
     *
     * @param name              name in the robot configuration
     * @param topTicksPerSecond encoder ticks per second at full power without a load
     * @return the new motor
     */
    public FakeMotor addMotor(String name, double topTicksPerSecond) {
        FakeMotor motor = new FakeMotor(topTicksPerSecond);
        hardwareMap.dcMotor.put(newName(name), motor.device());
        motors.add(motor);
        return motor;
    }

    /**
     * Adds a servo. It starts in the middle, at 0.5.
     *
     * @param name          name in the robot configuration
     * @param travelSeconds time from position 0 to position 1
     * @return the new servo
     */
    public FakeServo addServo(String name, double travelSeconds) {
        FakeServo servo = new FakeServo(travelSeconds);
        hardwareMap.servo.put(newName(name), servo.device());
        servos.add(servo);
        return servo;
    }

    /**
     * Adds a distance sensor. It sees nothing until you call {@link FakeDistanceSensor#setMeters(double)}.
     *
     * @param name           name in the robot configuration
     * @param farthestMeters farthest distance it can measure
     * @return the new sensor
     */
    public FakeDistanceSensor addDistanceSensor(String name, double farthestMeters) {
        FakeDistanceSensor sensor = new FakeDistanceSensor(farthestMeters);
        hardwareMap.put(newName(name), sensor.device());
        return sensor;
    }

    /**
     * Returns the hardware map with every device you added. A wrong name or type gives the same error as on the
     * robot. For other devices, put your own fake into it with {@code put}.
     *
     * @return hardware map for {@code opMode.hardwareMap}
     */
    public HardwareMap hardwareMap() {
        return hardwareMap;
    }

    /**
     * Plays one loop after the other: first your code, then everything moves for the time of one loop.
     *
     * @param seconds how long, from 0 to 3600
     * @param loop    your code; it gets the time of one loop in seconds, for example {@code opMode::tickLoop}
     */
    public void run(double seconds, DoubleConsumer loop) {
        checkTime(seconds);
        if (loop == null) {
            throw new IllegalArgumentException("There is no code to run");
        }
        long loops = Math.round(seconds / loopSeconds);
        for (long i = 0; i < loops; i++) {
            loop.accept(loopSeconds);
            step(loopSeconds);
        }
    }

    /**
     * Lets time pass without running any code.
     *
     * @param dtSeconds how long, from 0 to 3600
     */
    public void step(double dtSeconds) {
        checkTime(dtSeconds);
        for (FakeMotor motor : motors) {
            motor.step(dtSeconds);
        }
        for (FakeServo servo : servos) {
            servo.step(dtSeconds);
        }
        seconds += dtSeconds;
    }

    /**
     * Sets how long one loop takes in {@link #run}. It is 0.02 s until you change it. Try 0.05 to see what your
     * code does in slow loops.
     *
     * @param loopSeconds greater than 0, at most 3600
     */
    public void setLoopSeconds(double loopSeconds) {
        checkTime(FakeDevice.positive(loopSeconds, "The time of a loop"));
        this.loopSeconds = loopSeconds;
    }

    /** Returns how much time has passed in the test, in seconds. */
    public double getSeconds() {
        return seconds;
    }

    private String newName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("The device needs a name");
        }
        if (!names.add(trimmed)) {
            throw new IllegalArgumentException("There is already a device with the name " + trimmed);
        }
        return trimmed;
    }

    private static void checkTime(double seconds) {
        if (!(seconds >= 0.0 && seconds <= LONGEST_SECONDS)) {
            throw new IllegalArgumentException("The time must be from 0 to 3600 seconds, got " + seconds);
        }
    }

    /** The one from the SDK asks the Android system about the hub when a name is wrong. A PC cannot answer that. */
    private static final class PcHardwareMap extends HardwareMap {
        PcHardwareMap() {
            super(null, null);
        }

        @Override
        public <T> T tryGet(Class<? extends T> type, String deviceName) {
            List<HardwareDevice> devices = allDevicesMap.get(deviceName.trim());
            if (devices != null) {
                for (HardwareDevice device : devices) {
                    if (type.isInstance(device)) {
                        return type.cast(device);
                    }
                }
            }
            return null;
        }
    }
}
