package org.kodikas.ftclib.hardware;

import com.qualcomm.robotcore.hardware.PwmControl;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.hardware.ServoController;
import org.kodikas.ftclib.math.MathUtil;

/**
 * A servo for tests on a PC. It needs time to move, and the test sees where it really is. Your code only sees
 * the last command, as on the robot. Create it with {@link FakeRobot}.
 *
 * <p>The pulse range is remembered but changes nothing: 0 and 1 are always the two ends.</p>
 */
public final class FakeServo {
    private static final double MIDDLE = 0.5;

    private final double speed;
    private final Device device = new Device();
    private double position = MIDDLE;
    private double command = Double.NaN;
    private boolean dead;
    private boolean blocked;

    FakeServo(double travelSeconds) {
        speed = 1.0 / FakeDevice.positive(travelSeconds, "The time of the whole way");
    }

    /** Returns the servo as your robot code sees it. */
    public Servo device() {
        return device;
    }

    /** Returns where the servo really is, from 0 to 1. Direction and {@code scaleRange} do not change it. */
    public double getPosition() {
        return position;
    }

    /**
     * Puts the servo somewhere, for example where it stands before the match.
     *
     * @param position from 0 to 1
     */
    public void moveTo(double position) {
        if (!(position >= 0.0 && position <= 1.0)) {
            throw new IllegalArgumentException("The position must be from 0 to 1, got " + position);
        }
        this.position = position;
    }

    /**
     * Breaks or repairs the servo. A dead one never moves, for example because its cable is out.
     *
     * @param dead true to break it
     */
    public void setDead(boolean dead) {
        this.dead = dead;
    }

    /**
     * Holds the servo where it is, or lets it go again.
     *
     * @param blocked true to hold it
     */
    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    void step(double dtSeconds) {
        if (dead || blocked || !device.enabled || Double.isNaN(command)) {
            return;
        }
        double most = speed * dtSeconds;
        position += MathUtil.clamp(command - position, -most, most);
    }

    private final class Device extends FakeDevice implements Servo, PwmControl {
        private Direction direction = Direction.FORWARD;
        private double low = MIN_POSITION;
        private double high = MAX_POSITION;
        private PwmRange range = PwmRange.defaultRange;
        private boolean enabled = true;

        Device() {
            super("FakeServo");
        }

        @Override
        public void setPosition(double wanted) {
            double clipped = Double.isNaN(wanted) ? 0.0 : MathUtil.clamp(wanted, MIN_POSITION, MAX_POSITION);
            command = low + (direction == Direction.REVERSE ? 1.0 - clipped : clipped) * (high - low);
            enabled = true;
        }

        @Override
        public double getPosition() {
            if (Double.isNaN(command)) {
                return 0.0;
            }
            double part = MathUtil.clamp((command - low) / (high - low), MIN_POSITION, MAX_POSITION);
            return direction == Direction.REVERSE ? 1.0 - part : part;
        }

        @Override
        public void scaleRange(double min, double max) {
            double newLow = MathUtil.clamp(min, MIN_POSITION, MAX_POSITION);
            double newHigh = MathUtil.clamp(max, MIN_POSITION, MAX_POSITION);
            if (!(newLow < newHigh)) {
                throw new IllegalArgumentException("min must be less than max");
            }
            low = newLow;
            high = newHigh;
        }

        @Override
        public void setDirection(Direction direction) {
            this.direction = direction;
        }

        @Override
        public Direction getDirection() {
            return direction;
        }

        @Override
        public void setPwmRange(PwmRange range) {
            this.range = range;
        }

        @Override
        public PwmRange getPwmRange() {
            return range;
        }

        @Override
        public void setPwmEnable() {
            enabled = true;
        }

        @Override
        public void setPwmDisable() {
            enabled = false;
        }

        @Override
        public boolean isPwmEnabled() {
            return enabled;
        }

        @Override
        public void setPulseWidth(double microseconds) {
            throw cannot("setPulseWidth");
        }

        @Override
        public double getPulseWidth() {
            throw cannot("getPulseWidth");
        }

        @Override
        public ServoController getController() {
            throw cannot("getController");
        }

        @Override
        public int getPortNumber() {
            throw cannot("getPortNumber");
        }
    }
}
