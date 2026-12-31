package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import org.junit.Test;
import org.kodikas.ftclib.DocLessonsTest.*;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.KodiOpMode;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;
import org.kodikas.ftclib.pursuit.KodiPathChain;

/**
 * Holds the code of the lessons 6 to 9 in {@code ftc-lib/docs}: the inside of the library, lifts,
 * bigger Autos and finding bugs. {@link DocExamplesTest} compares the pages with it.
 */
public class DocWorkshopTest {

    // ------------------------------------------------------------------ the inside

    @Test
    public void oneLoopAlwaysRunsInTheSameOrder() {
        // doc:begin looporder
        List<String> order = new ArrayList<>();
        Subsystem lift = new Subsystem() {
            @Override
            public int subsystemId() {
                return 3;
            }

            @Override
            public void readSensors(double dtSeconds) {
                order.add("read");
            }

            @Override
            public void compute(double dtSeconds) {
                order.add("compute");
            }

            @Override
            public void writeActuators() {
                order.add("write");
            }
        };
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(lift);
        scheduler.setBulkCacheHook(() -> order.add("clear"));
        scheduler.setPowerBudgetHook(dt -> order.add("battery"));
        scheduler.schedule(Commands.run(() -> order.add("command"), lift.requirementMask()));

        scheduler.tick(0.02);

        assertEquals(Arrays.asList("clear", "read", "command", "compute", "battery", "write"), order);
        // doc:end
    }

    @Test
    public void requirementsAreBits() {
        // doc:begin masks
        int drive = 1 << 0;                      // 0001
        int lift = 1 << 2;                       // 0100
        int both = drive | lift;                 // 0101: a command that uses both
        boolean conflict = (both & lift) != 0;   // true: it stops a command that uses the lift
        // doc:end
        assertEquals(5, both);
        assertTrue(conflict);
    }

    // doc:begin linefollower
    static final class LineFollower {
        private static final double MAX_SPEED = 1.0;     // m/s
        private static final double BRAKING = 1.5;       // m/s, lost per second
        private static final double BACK_TO_LINE = 2.5;  // higher returns more sharply

        private final ChassisSpeeds field = new ChassisSpeeds();
        private final Vec2d start;
        private final Vec2d along; // direction of the line, one unit long
        private final double length;
        private double metersLeft;

        LineFollower(Vec2d start, Vec2d end) {
            this.start = start;
            length = start.distanceTo(end);
            along = Vec2d.of((end.x - start.x) / length, (end.y - start.y) / length);
            metersLeft = length;
        }

        void update(Pose2d robot, ChassisSpeeds wanted) {
            // 1. Where on the line am I?
            double x = robot.x - start.x;
            double y = robot.y - start.y;
            double done = x * along.x + y * along.y;    // meters along the line
            double beside = along.x * y - along.y * x;  // meters beside it, left is positive
            metersLeft = length - done;

            // 2. Which way should I drive? Forward, and a bit back to the line.
            double wayX = along.x + BACK_TO_LINE * beside * along.y;
            double wayY = along.y - BACK_TO_LINE * beside * along.x;
            double size = Math.hypot(wayX, wayY);

            // 3. How fast may I go, so that I can still stop at the end?
            double speed = Math.min(MAX_SPEED, Math.sqrt(2.0 * BRAKING * Math.max(0.0, metersLeft)));

            // 4. The field direction becomes forward and left of the robot.
            field.set(speed * wayX / size, speed * wayY / size, 0.0);
            field.fieldToRobotInto(robot.heading, wanted);
        }

        boolean isFinished() {
            return metersLeft < 0.02;
        }
    }
    // doc:end

    @Test
    public void theSmallFollowerReturnsToItsLineAndStops() {
        for (double heading : new double[] {0.0, 1.0, Math.PI}) {
            for (double offset : new double[] {-0.15, 0.0, 0.15}) {
                Vec2d end = Vec2d.of(1.5, 1.5);
                LineFollower follower = new LineFollower(Vec2d.of(0.3, 0.3), end);
                Pose2d robot = Pose2d.of(0.3 - offset, 0.3 + offset, heading);
                ChassisSpeeds wanted = new ChassisSpeeds();
                ChassisSpeeds field = new ChassisSpeeds();
                double time = 0.0;
                do {
                    follower.update(robot, wanted);
                    wanted.robotToFieldInto(robot.heading, field);
                    robot.set(robot.x + field.vx * 0.01, robot.y + field.vy * 0.01, heading);
                    time += 0.01;
                    assertTrue(time < 5.0);
                } while (!follower.isFinished());
                assertEquals(end.x, robot.x, 0.03);
                assertEquals(end.y, robot.y, 0.03);
                assertTrue("it brakes before the end", Math.hypot(field.vx, field.vy) < 0.35);
            }
        }
    }

    // ------------------------------------------------------------------ lifts and arms

    // doc:begin pid
    static final class Pid {
        private final double kP;
        private final double kI;
        private final double kD;
        private final double maxFromI; // the most power the I part may add
        private double sum;
        private double lastMeasured = Double.NaN;

        Pid(double kP, double kI, double kD, double maxFromI) {
            this.kP = kP;
            this.kI = kI;
            this.kD = kD;
            this.maxFromI = maxFromI;
        }

        /** Forgets the past. Call it when a new movement starts. */
        void reset() {
            sum = 0.0;
            lastMeasured = Double.NaN;
        }

        double calculate(double wanted, double measured, double dtSeconds) {
            double error = wanted - measured;
            double speed = 0.0;
            if (dtSeconds > 0.0) {
                if (!Double.isNaN(lastMeasured)) {
                    speed = (measured - lastMeasured) / dtSeconds;
                }
                lastMeasured = measured;
                sum = MathUtil.clamp(sum + kI * error * dtSeconds, -maxFromI, maxFromI);
            }
            return kP * error + sum - kD * speed;
        }
    }
    // doc:end

    // doc:begin lift
    static final class Lift implements Subsystem {
        static final int ID = 3;
        static final double HIGHEST = 0.60;                 // meters, just below the top
        private static final double TICKS_PER_METER = 4000; // measure it
        private static final double HOLD_POWER = 0.12;      // carries the weight
        private static final double MAX_UP = 1.0;
        private static final double MAX_DOWN = 0.40;        // gravity helps on the way down
        private static final double CLOSE_ENOUGH = 0.01;    // meters
        private static final double JAM_SECONDS = 0.40;

        private final Pid pid = new Pid(8.0, 0.0, 0.50, 0.0);
        private final CachedMotor motor;
        private final IntSupplier encoder;
        private double height;
        private double lastHeight;
        private double wantedHeight;
        private double pushing; // seconds of pushing without moving
        private boolean jammed;
        private double dt;

        Lift(CachedMotor motor, IntSupplier encoder) {
            this.motor = motor;
            this.encoder = encoder;
        }

        @Override
        public int subsystemId() {
            return ID;
        }

        void goTo(double meters) {
            wantedHeight = MathUtil.clamp(meters, 0.0, HIGHEST);
            jammed = false;
            pushing = 0.0;
            pid.reset();
        }

        double height() {
            return height;
        }

        boolean isThere() {
            return !jammed && Math.abs(wantedHeight - height) < CLOSE_ENOUGH;
        }

        boolean isJammed() {
            return jammed;
        }

        @Override
        public void readSensors(double dtSeconds) {
            dt = dtSeconds;
            lastHeight = height;
            height = encoder.getAsInt() / TICKS_PER_METER;
        }

        @Override
        public void compute(double dtSeconds) {
            double power = HOLD_POWER + pid.calculate(wantedHeight, height, dtSeconds);
            if (wantedHeight == 0.0 && height < CLOSE_ENOUGH) {
                power = 0.0; // it rests at the bottom
            }
            power = MathUtil.clamp(power, -MAX_DOWN, MAX_UP);

            boolean still = Math.abs(height - lastHeight) < 0.02 * dtSeconds; // under 2 cm/s
            boolean hard = Math.abs(power - HOLD_POWER) > 0.30;
            pushing = still && hard ? pushing + dtSeconds : 0.0;
            jammed |= pushing > JAM_SECONDS;
            motor.setTargetPower(jammed ? 0.0 : power);
        }

        @Override
        public void writeActuators() {
            motor.flush(dt);
        }

        void stop() {
            MotorShutdown.stopAll(motor);
        }
    }
    // doc:end

    // doc:begin liftto
    static final class LiftTo implements Command {
        private final Lift lift;
        private final double meters;

        LiftTo(Lift lift, double meters) {
            this.lift = lift;
            this.meters = meters;
        }

        @Override
        public int requirementsMask() {
            return lift.requirementMask();
        }

        @Override
        public void init() {
            lift.goTo(meters);
        }

        @Override
        public boolean isFinished() {
            return lift.isThere();
        }

        @Override
        public void end(boolean interrupted) {
            if (interrupted && !lift.isJammed()) {
                lift.goTo(lift.height()); // hold it where it is
            }
        }
    }
    // doc:end

    /** A lift with weight and friction: motor power gives a force, the rest slows it down. */
    private static final class LiftWorld {
        double height;
        double speed;
        double blockedAt = 9.0;
        double strength = 60.0;
        double drag = 50.0;
        boolean unplugged;

        int ticks() {
            return unplugged ? 0 : (int) Math.round(height * 4000);
        }

        void step(double power, double dt) {
            for (int i = 0; i < 10; i++) {
                double push = strength * (power - 0.12) - drag * speed;
                speed += push * dt / 10;
                height += speed * dt / 10;
                double top = Math.min(0.63, blockedAt);
                if (height <= 0.0 && speed < 0.0 || height >= top && speed > 0.0) {
                    height = MathUtil.clamp(height, 0.0, top);
                    speed = 0.0;
                }
            }
        }
    }

    private static CachedMotor scoringMotor() {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, null, 0.0);
    }

    @Test
    public void theLiftReachesEveryHeightAndHoldsIt() {
        theLiftReachesEveryHeight(60.0, 50.0);
        theLiftReachesEveryHeight(25.0, 8.0); // the lift of the page, which swings more easily
    }

    private static void theLiftReachesEveryHeight(double strength, double drag) {
        LiftWorld world = new LiftWorld();
        world.strength = strength;
        world.drag = drag;
        CachedMotor motor = scoringMotor();
        Lift lift = new Lift(motor, world::ticks);
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(lift);
        for (double target : new double[] {0.30, 0.60, 0.05, 0.45, 0.0}) {
            Command move = new LiftTo(lift, target);
            scheduler.schedule(move);
            double time = 0.0;
            double highest = 0.0;
            while (scheduler.isScheduled(move)) {
                scheduler.tick(0.02);
                world.step(motor.getLastAppliedPower(), 0.02);
                highest = Math.max(highest, world.height);
                time += 0.02;
                assertTrue("too slow to " + target, time < 2.5);
            }
            for (int i = 0; i < 100; i++) {
                scheduler.tick(0.02);
                world.step(motor.getLastAppliedPower(), 0.02);
                highest = Math.max(highest, world.height);
                assertEquals(target, world.height, 0.012);
                assertFalse(lift.isJammed());
            }
            assertTrue("never against the top", highest < 0.62);
        }
        assertEquals("no power at the bottom", 0.0, motor.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aBlockedLiftOrADeadEncoderStopsTheMotor() {
        for (boolean unplugged : new boolean[] {false, true}) {
            LiftWorld world = new LiftWorld();
            world.unplugged = unplugged;
            world.blockedAt = unplugged ? 9.0 : 0.10;
            CachedMotor motor = scoringMotor();
            Lift lift = new Lift(motor, world::ticks);
            KodiScheduler scheduler = new KodiScheduler();
            scheduler.registerSubsystem(lift);
            Command tryIt = Commands.race(new LiftTo(lift, 0.60), new WaitSeconds(3.0));
            scheduler.schedule(tryIt);
            for (int i = 0; i < 75; i++) {
                scheduler.tick(0.02);
                world.step(motor.getLastAppliedPower(), 0.02);
            }
            assertTrue(lift.isJammed());
            assertFalse("a jammed lift has not arrived", lift.isThere());
            assertTrue(scheduler.isScheduled(tryIt));
            for (int i = 0; i < 100; i++) {
                scheduler.tick(0.02);
                assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
            }
            assertFalse(scheduler.isScheduled(tryIt));
            lift.goTo(0.05);
            assertFalse("a new target tries again", lift.isJammed());
        }
    }

    @Test
    public void anInterruptedLiftHoldsItsHeight() {
        LiftWorld world = new LiftWorld();
        CachedMotor motor = scoringMotor();
        Lift lift = new Lift(motor, world::ticks);
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(lift);
        Command up = new LiftTo(lift, 0.60);
        scheduler.schedule(up);
        for (int i = 0; i < 15; i++) {
            scheduler.tick(0.02);
            world.step(motor.getLastAppliedPower(), 0.02);
        }
        double here = lift.height();
        assertTrue(here > 0.05 && here < 0.55);
        scheduler.cancel(up);
        for (int i = 0; i < 150; i++) {
            scheduler.tick(0.02);
            world.step(motor.getLastAppliedPower(), 0.02);
        }
        assertEquals(here, world.height, 0.02);
    }

    @Test
    public void theIPartIsLimitedAndTheDPartBrakes() {
        Pid onlyI = new Pid(0.0, 1.0, 0.0, 0.2);
        double power = 0.0;
        for (int i = 0; i < 1000; i++) {
            power = onlyI.calculate(1.0, 0.0, 0.02);
        }
        assertEquals(0.2, power, 1.0e-9);
        onlyI.reset();
        assertEquals(0.02, onlyI.calculate(1.0, 0.0, 0.02), 1.0e-9);
        Pid onlyD = new Pid(0.0, 0.0, 0.5, 0.0);
        assertEquals(0.0, onlyD.calculate(9.0, 0.0, 0.02), 0.0);
        assertEquals(-0.25, onlyD.calculate(9.0, 0.01, 0.02), 1.0e-9);
        assertEquals("no time has passed", 0.0, onlyD.calculate(9.0, 0.01, 0.0), 1.0e-9);
    }

    @Test
    public void anArmNeedsLessHoldPowerWhenItPointsUp() {
        Pid pid = new Pid(1.5, 0.0, 0.1, 0.0);
        int ticks = 0;
        double wantedAngle = 0.0;
        double dtSeconds = 0.02;
        double ticksPerRadian = 500.0;
        // doc:begin armhold
        double startAngle = Math.toRadians(-40.0);  // where the arm rests, 0 is level
        double levelPower = 0.20;                   // holds the arm when it is level

        double angle = startAngle + ticks / ticksPerRadian;
        double power = levelPower * Math.cos(angle)
                + pid.calculate(wantedAngle, angle, dtSeconds);
        // doc:end
        assertEquals(0.20 * Math.cos(Math.toRadians(40.0)) + 1.5 * Math.toRadians(40.0), power, 1.0e-9);
        // A whole movement with weight, from the rest position up to 80 degrees and back to level.
        double at = startAngle;
        double turn = 0.0;
        pid.reset();
        for (double goal : new double[] {Math.toRadians(80.0), 0.0}) {
            for (int i = 0; i < 200; i++) {
                double push = levelPower * Math.cos(at) + pid.calculate(goal, at, 0.02);
                for (int k = 0; k < 10; k++) {
                    turn += (80.0 * (MathUtil.clamp(push, -1.0, 1.0) - 0.20 * Math.cos(at)) - 12.0 * turn) * 0.002;
                    at += turn * 0.002;
                }
            }
            assertEquals(goal, at, 0.02);
        }
    }

    // ------------------------------------------------------------------ states and bigger Autos

    // doc:begin intake
    static final class Intake implements Subsystem {
        enum State { OFF, COLLECTING, HOLDING, RELEASING }

        static final int ID = 4;
        private static final double RELEASE_SECONDS = 0.5;

        private final CachedMotor motor;
        private final BooleanSupplier hasPiece;
        private State state = State.OFF;
        private double secondsInState;
        private double dt;

        Intake(CachedMotor motor, BooleanSupplier hasPiece) {
            this.motor = motor;
            this.hasPiece = hasPiece;
        }

        @Override
        public int subsystemId() {
            return ID;
        }

        State state() {
            return state;
        }

        void collect() {
            if (state == State.OFF) {
                change(State.COLLECTING);
            }
        }

        void release() {
            if (state == State.HOLDING) {
                change(State.RELEASING);
            }
        }

        void off() {
            change(State.OFF);
        }

        private void change(State next) {
            state = next;
            secondsInState = 0.0;
        }

        @Override
        public void compute(double dtSeconds) {
            dt = dtSeconds;
            secondsInState += dtSeconds;
            switch (state) {
                case COLLECTING:
                    motor.setTargetPower(1.0);
                    if (hasPiece.getAsBoolean()) {
                        change(State.HOLDING);
                    }
                    break;
                case HOLDING:
                    motor.setTargetPower(0.1);
                    break;
                case RELEASING:
                    motor.setTargetPower(-0.6);
                    if (secondsInState >= RELEASE_SECONDS) {
                        change(State.OFF);
                    }
                    break;
                default:
                    motor.setTargetPower(0.0);
                    break;
            }
        }

        @Override
        public void writeActuators() {
            motor.flush(dt);
        }

        void stop() {
            MotorShutdown.stopAll(motor);
        }
    }
    // doc:end

    @Test
    public void theIntakeFollowsItsStates() {
        boolean[] piece = {false};
        CachedMotor motor = scoringMotor();
        Intake intake = new Intake(motor, () -> piece[0]);
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(intake);
        intake.release();
        scheduler.tick(0.02);
        assertEquals("nothing to release", Intake.State.OFF, intake.state());
        intake.collect();
        for (int i = 0; i < 50; i++) {
            scheduler.tick(0.02);
        }
        assertEquals(1.0, motor.getLastAppliedPower(), 0.0);
        piece[0] = true;
        scheduler.tick(0.02);
        assertEquals(Intake.State.HOLDING, intake.state());
        intake.collect();
        scheduler.tick(0.02);
        assertEquals("it is full already", 0.1, motor.getLastAppliedPower(), 0.0);
        intake.release();
        int loops = 0;
        while (intake.state() == Intake.State.RELEASING) {
            scheduler.tick(0.02);
            assertEquals(-0.6, motor.getLastAppliedPower(), 0.0);
            loops++;
        }
        assertEquals(25, loops, 1);
        scheduler.tick(0.02);
        assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
    }

    // doc:begin choose
    static final class Choose implements Command {
        private final BooleanSupplier question;
        private final Command yes;
        private final Command no;
        private Command chosen;

        Choose(BooleanSupplier question, Command yes, Command no) {
            this.question = question;
            this.yes = yes;
            this.no = no;
        }

        @Override
        public int requirementsMask() {
            return yes.requirementsMask() | no.requirementsMask();
        }

        @Override
        public void init() {
            chosen = question.getAsBoolean() ? yes : no; // asked once, when it starts
            chosen.init();
        }

        @Override
        public void execute(double dtSeconds) {
            chosen.execute(dtSeconds);
        }

        @Override
        public boolean isFinished() {
            return chosen.isFinished();
        }

        @Override
        public void end(boolean interrupted) {
            chosen.end(interrupted);
        }
    }
    // doc:end

    // doc:begin cycles
    abstract static class CycleAuto extends KodiOpMode {
        private static final double AUTO_SECONDS = 29.5;  // everything stops here
        private static final double CYCLE_SECONDS = 8.0;  // one cycle and parking, measure it

        private final Vec2d start = Vec2d.of(0.30, 0.60);
        private final Vec2d goal = Vec2d.of(1.50, 0.60);
        private final Vec2d pieces = Vec2d.of(1.50, 1.80);
        private final Vec2d parking = Vec2d.of(0.60, 0.60);

        private Robot robot;
        private Lift lift;
        private Command routine;
        private double seconds;

        @Override
        protected void onInit() {
            robot = new Robot(hardwareMap, getScheduler());
            DcMotorEx raw = hardwareMap.get(DcMotorEx.class, "lift");
            CachedMotor liftMotor = new CachedMotor(
                    raw, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, robot.power);
            liftMotor.configure(DcMotorSimple.Direction.FORWARD,
                    DcMotor.RunMode.RUN_WITHOUT_ENCODER, DcMotor.ZeroPowerBehavior.BRAKE);
            lift = new Lift(liftMotor, raw::getCurrentPosition);
            getScheduler().registerSubsystem(lift);

            Command wholeAuto = Commands.sequence(
                    Commands.waitUntil(robot.odometry::isReady),
                    Commands.parallel(drive(start, goal), liftTo(0.45)),
                    score(),
                    cycleIfTime(),
                    cycleIfTime(),
                    drive(goal, parking));
            routine = Commands.race(wholeAuto, Commands.waitUntil(() -> seconds >= AUTO_SECONDS));
        }

        private Command cycleIfTime() {
            Command cycle = Commands.sequence(
                    drive(goal, pieces),
                    new WaitSeconds(0.5),               // your intake works here
                    onlyAt(pieces, Commands.parallel(drive(pieces, goal), liftTo(0.45))),
                    score());
            return new Choose(() -> seconds + CYCLE_SECONDS < AUTO_SECONDS, cycle, nothing());
        }

        private Command score() {
            return onlyAt(goal, Commands.sequence(
                    new WaitSeconds(0.3),               // your claw opens here
                    liftTo(0.0)));
        }

        private Command liftTo(double meters) {
            return Commands.race(new LiftTo(lift, meters), new WaitSeconds(2.0));
        }

        private Command drive(Vec2d from, Vec2d to) {
            KodiPathChain path = KodiPathChain.builder(Pose2d.of(from.x, from.y, 0.0))
                    .lineTo(to)
                    .withConstantHeading(0.0)
                    .build();
            Command follow = new FollowPath(robot.drive, robot.odometry, path, getScheduler());
            return onlyAt(from, Commands.race(follow, new WaitSeconds(4.0)));
        }

        /** Skips the command when the robot is somewhere else, for example after a crash. */
        private Command onlyAt(Vec2d place, Command command) {
            return new Choose(
                    () -> Math.hypot(robot.odometry.pose().x - place.x,
                            robot.odometry.pose().y - place.y) < 0.10,
                    command, nothing());
        }

        private static Command nothing() {
            return Commands.runOnce(() -> { });
        }

        @Override
        protected void onStart() {
            seconds = 0.0;
            robot.odometry.startAt(Pose2d.of(start.x, start.y, 0.0));
            getScheduler().schedule(routine);
        }

        @Override
        protected void onLoop(double dtSeconds) {
            seconds += getLastElapsedSeconds();
        }

        @Override
        protected void onStop() {
            if (robot != null) {
                robot.drive.stop();
            }
            if (lift != null) {
                lift.stop();
            }
        }
    }
    // doc:end

    /** A whole robot for {@link CycleAuto}: the wheels move the odometry, the lift has a weight. */
    private static final class AutoWorld {
        final CycleAuto auto = new CycleAuto() { };
        final FakePinpoint pinpoint = new FakePinpoint();
        final LiftWorld liftWorld = new LiftWorld();
        final Map<String, Double> power = new HashMap<>();
        double slower = 1.0;
        double wallAtY = 99.0;
        double time;
        double liftHighest;
        int liftTrips;
        boolean liftWasUp;
        double farthestY;

        AutoWorld() {
            HardwareMap map = new HardwareMap(null, null) {
                @Override
                public <T> T get(Class<? extends T> type, String name) {
                    if (type == GoBildaPinpointDriver.class) {
                        return type.cast(pinpoint);
                    }
                    return type.cast(motor(name));
                }

                @Override
                public <T> List<T> getAll(Class<? extends T> type) {
                    return new ArrayList<>();
                }
            };
            auto.hardwareMap = map;
        }

        private DcMotorEx motor(String name) {
            return (DcMotorEx) Proxy.newProxyInstance(DocWorkshopTest.class.getClassLoader(),
                    new Class<?>[] {DcMotorEx.class}, (proxy, method, arguments) -> {
                        if (method.getName().equals("setPower")) {
                            power.put(name, (Double) arguments[0]);
                        }
                        if (method.getName().equals("getCurrentPosition")) {
                            return liftWorld.ticks();
                        }
                        Class<?> type = method.getReturnType();
                        if (type == double.class) {
                            return 0.0;
                        }
                        if (type == int.class) {
                            return 0;
                        }
                        return type == boolean.class ? (Object) false : null;
                    });
        }

        void run(double seconds) {
            ChassisSpeeds speed = new ChassisSpeeds();
            auto.initialize();
            auto.startMatch();
            for (time = 0.0; time < seconds; time += 0.02) {
                auto.tickLoop(0.02);
                speed.copyFrom(DocLessonsTest.wantedBy(auto.robot.drive));
                speed.set(speed.vx / slower, speed.vy / slower, speed.omega);
                if (pinpoint.at.y > wallAtY && speed.vy > 0.0) {
                    speed.vy = 0.0;
                }
                pinpoint.drive(speed, 0.02);
                liftWorld.step(power.getOrDefault("lift", 0.0), 0.02);
                liftHighest = Math.max(liftHighest, liftWorld.height);
                farthestY = Math.max(farthestY, auto.robot.odometry.pose().y);
                boolean up = liftWorld.height > 0.40;
                if (up && !liftWasUp) {
                    liftTrips++;
                }
                liftWasUp = up || liftWorld.height > 0.05 && liftWasUp;
            }
        }
    }

    @Test
    public void theLiftIsCreatedInOnInit() {
        HardwareMap hardwareMap = new AutoWorld().auto.hardwareMap;
        KodiScheduler scheduler = new KodiScheduler();
        Robot robot = new Robot(hardwareMap, scheduler);
        // doc:begin createlift
        DcMotorEx raw = hardwareMap.get(DcMotorEx.class, "lift");
        CachedMotor motor = new CachedMotor(
                raw, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, robot.power);
        motor.configure(DcMotorSimple.Direction.FORWARD,
                DcMotor.RunMode.RUN_WITHOUT_ENCODER, DcMotor.ZeroPowerBehavior.BRAKE);
        Lift lift = new Lift(motor, raw::getCurrentPosition);
        scheduler.registerSubsystem(lift); // in an OpMode: getScheduler()
        // doc:end
        lift.goTo(0.30);
        scheduler.tick(0.02);
        assertEquals(1.0, motor.getLastWrittenPower(), 0.0);
    }

    @Test
    public void theBigAutoDoesBothCyclesAndParks() {
        AutoWorld world = new AutoWorld();
        world.run(29.0);
        assertEquals(3, world.liftTrips);
        assertEquals(0.60, world.auto.robot.odometry.pose().x, 0.09);
        assertEquals(0.60, world.auto.robot.odometry.pose().y, 0.09);
        assertEquals(0.0, world.liftWorld.height, 0.02);
        assertFalse(world.auto.getScheduler().isScheduled(world.auto.routine));
        world.auto.stopMatch();
        for (double left : world.power.values()) {
            assertEquals(0.0, left, 0.0);
        }
    }

    @Test
    public void aBlockedRobotSkipsTheRestOfTheAuto() {
        AutoWorld world = new AutoWorld();
        world.wallAtY = 0.60; // the odometry starts at zero, so this is y = 1.20 m on the field
        world.run(31.0);
        assertEquals("only the first piece", 1, world.liftTrips);
        assertTrue(world.auto.robot.odometry.pose().y > 1.0);
        assertEquals(0.0, DocLessonsTest.wantedBy(world.auto.robot.drive).vx, 0.0);
        assertEquals(0.0, DocLessonsTest.wantedBy(world.auto.robot.drive).vy, 0.0);
        assertEquals(0.0, world.liftWorld.height, 0.02);
        assertFalse(world.auto.getScheduler().isScheduled(world.auto.routine));
    }

    @Test
    public void aLateAutoSkipsACycleAndEndsInTime() {
        for (double late : new double[] {10.0, 16.0, 20.0, 28.0}) {
            AutoWorld world = new AutoWorld();
            CycleAuto auto = world.auto;
            auto.initialize();
            auto.startMatch();
            auto.seconds = late;
            ChassisSpeeds speed = new ChassisSpeeds();
            int trips = 0;
            boolean up = false;
            while (auto.seconds < 29.5) {
                auto.tickLoop(0.02);
                world.pinpoint.drive(speed.copyFrom(DocLessonsTest.wantedBy(auto.robot.drive)), 0.02);
                world.liftWorld.step(world.power.getOrDefault("lift", 0.0), 0.02);
                trips += !up && world.liftWorld.height > 0.40 ? 1 : 0;
                up = world.liftWorld.height > (up ? 0.05 : 0.40);
            }
            auto.tickLoop(0.02);
            assertFalse(auto.getScheduler().isScheduled(auto.routine));
            assertEquals(0.0, Math.hypot(DocLessonsTest.wantedBy(auto.robot.drive).vx, DocLessonsTest.wantedBy(auto.robot.drive).vy), 0.0);
            assertEquals("late by " + late, late < 12.0 ? 3 : late < 18.0 ? 2 : 1, trips);
            if (late < 25.0) {
                assertEquals(0.60, auto.robot.odometry.pose().x, 0.09);
            }
        }
    }

    // ------------------------------------------------------------------ finding bugs

    static final class TurnBefore {
        // doc:begin bugcode
        static double turnSpeed(double wantedHeading, double heading) {
            double error = wantedHeading - heading;
            return 3.0 * error; // rad/s, positive turns left
        }
        // doc:end
    }

    static final class TurnToHeading {
        // doc:begin bugfix
        static double turnSpeed(double wantedHeading, double heading) {
            double error = MathUtil.angleDiffRad(wantedHeading, heading);
            return 3.0 * error; // rad/s, positive turns left
        }
        // doc:end
    }

    // doc:begin bugtest
    public static class TurnToHeadingTest {
        @Test
        public void turnsTheShortWayPastTheBack() {
            double heading = Math.toRadians(170.0);
            double wanted = Math.toRadians(-170.0);

            double speed = TurnToHeading.turnSpeed(wanted, heading);

            assertEquals(3.0 * Math.toRadians(20.0), speed, 1.0e-9); // 20° to the left
        }
    }
    // doc:end

    @Test
    public void theBugTestFailsBeforeAndPassesAfter() {
        double before = TurnBefore.turnSpeed(Math.toRadians(-170.0), Math.toRadians(170.0));
        assertEquals("the long way round", 3.0 * Math.toRadians(-340.0), before, 1.0e-9);
        new TurnToHeadingTest().turnsTheShortWayPastTheBack();
        for (int a = -180; a < 180; a += 10) {
            double fixed = TurnToHeading.turnSpeed(Math.toRadians(a + 90.0), Math.toRadians(a));
            assertEquals(3.0 * Math.toRadians(90.0), fixed, 1.0e-9);
        }
    }

    @Test
    public void theValuesOnTheWayToAMotorAreShown() {
        CachedMotor motor = scoringMotor();
        Lift lift = new Lift(motor, () -> 400);
        Command raise = new LiftTo(lift, 0.45);
        KodiOpMode opMode = new KodiOpMode() {
            @Override
            protected void onInit() {
                getScheduler().registerSubsystem(lift);
            }

            @Override
            protected void onLoop(double dtSeconds) {
                // doc:begin chain
                telemetryCompact.beginTick();
                telemetryCompact.addBoolean("1 button", gamepad1.a);
                telemetryCompact.addBoolean("2 command", getScheduler().isScheduled(raise));
                telemetryCompact.addDouble("3 wanted power", motor.getTargetPower(), 2);
                telemetryCompact.addDouble("4 sent power", motor.getLastWrittenPower(), 2);
                telemetryCompact.addDouble("5 height", lift.height(), 3);
                telemetryCompact.commitTick();
                // doc:end
                getScheduler().schedule(raise);
            }

            String shown(int slot) {
                return telemetryCompact.getSlotCaption(slot) + " " + telemetryCompact.getSlotValue(slot);
            }

            @Override
            public String toString() {
                return shown(0) + ", " + shown(1) + ", " + shown(2);
            }
        };
        opMode.gamepad1 = new com.qualcomm.robotcore.hardware.Gamepad();
        opMode.initialize();
        opMode.startMatch();
        for (int i = 0; i < 12; i++) {
            opMode.tickLoop(0.02);
        }
        assertEquals("3 wanted power 1.00, 4 sent power 1.00, 5 height 0.100", opMode.toString());
    }

    @Test
    public void aNewCommandInEveryLoopNeverGetsAnywhere() {
        int[] opened = {0};
        int clawMask = 1 << 5;
        Command openClaw = Commands.runOnce(() -> opened[0]++, clawMask);
        KodiScheduler scheduler = new KodiScheduler();
        boolean buttonHeld = true;
        for (int i = 0; i < 100; i++) {
            // doc:begin restart
            // Wrong: a new command in every loop. Each one stops the one before.
            if (buttonHeld) {
                scheduler.schedule(Commands.sequence(new WaitSeconds(0.3), openClaw));
            }
            // doc:end
            scheduler.tick(0.02);
        }
        assertEquals(0, opened[0]);
        scheduler.reset();
        Command once = Commands.sequence(new WaitSeconds(0.3), openClaw);
        scheduler.schedule(once);
        for (int i = 0; i < 30; i++) {
            scheduler.tick(0.02);
        }
        assertEquals(1, opened[0]);
    }

    @Test
    public void theCrashInTheLessonIsReal() {
        try {
            new KodiScheduler().registerSubsystem(new Subsystem() {
                @Override
                public int subsystemId() {
                    return 16;
                }
            });
            throw new AssertionError("no crash");
        } catch (IllegalArgumentException crash) {
            assertEquals("Subsystem ID must be in [0, 15], got 16", crash.getMessage());
            assertEquals("registerSubsystem", crash.getStackTrace()[0].getMethodName());
        }
    }

    @Test
    public void theSilentBugsOfTheListAreReal() {
        assertEquals(0.0, 1 / 2 * 0.8, 0.0);
        assertEquals(0.4, 1.0 / 2 * 0.8, 0.0);
    }

    @Test
    public void twoSubsystemsWithTheSameNumberStopTheOpModeAtOnce() {
        Subsystem first = () -> 1;
        Subsystem second = () -> 1;
        assertThrows(IllegalArgumentException.class, () -> new KodiScheduler().registerSubsystems(first, second));
    }
}
