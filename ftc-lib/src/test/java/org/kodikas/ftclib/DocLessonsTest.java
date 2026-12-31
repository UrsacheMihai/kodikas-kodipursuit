package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.I2cDeviceSynchSimple;
import java.lang.reflect.Proxy;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.UnnormalizedAngleUnit;
import org.junit.Test;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.drive.Drive;
import org.kodikas.ftclib.drive.TankDrive;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.CachedServo;
import org.kodikas.ftclib.hardware.KodiOpMode;
import org.kodikas.ftclib.hardware.LynxHubManager;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.pursuit.ArcLengthTable;
import org.kodikas.ftclib.pursuit.GuidedVectorField;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.PursuitFollower;
import org.kodikas.ftclib.pursuit.PathConstraints;
import org.kodikas.ftclib.pursuit.QuinticBezier;
import org.kodikas.ftclib.pursuit.TankFollower;
import org.kodikas.ftclib.pursuit.VelocityEnvelope;
import org.kodikas.ftclib.calibration.DeadWheelSpinCalibrator;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.localization.VisionMeasurement;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/**
 * Holds the code of the lessons and guides in {@code ftc-lib/docs}. The page generator copies the
 * marked parts, and {@link DocExamplesTest} compares every page with them.
 */
public class DocLessonsTest {

    // doc:begin drive
    static final class MecanumDrive implements Subsystem {
        static final int ID = 1;
        static final double MAX_SPEED = 1.7;    // m/s at full power: measure yours
        static final double TURN_RADIUS = 0.35; // meters: half the width + half the length

        private final CachedMotor frontLeft;
        private final CachedMotor frontRight;
        private final CachedMotor backLeft;
        private final CachedMotor backRight;
        private final ChassisSpeeds wanted = new ChassisSpeeds();
        private double dt;

        MecanumDrive(CachedMotor frontLeft, CachedMotor frontRight,
                CachedMotor backLeft, CachedMotor backRight) {
            this.frontLeft = frontLeft;
            this.frontRight = frontRight;
            this.backLeft = backLeft;
            this.backRight = backRight;
        }

        @Override
        public int subsystemId() {
            return ID;
        }

        void setSpeeds(ChassisSpeeds robotSpeeds) {
            wanted.copyFrom(robotSpeeds);
        }

        @Override
        public void compute(double dtSeconds) {
            dt = dtSeconds;
            double turn = wanted.omega * TURN_RADIUS;
            double fl = wanted.vx - wanted.vy - turn;
            double fr = wanted.vx + wanted.vy + turn;
            double bl = wanted.vx + wanted.vy - turn;
            double br = wanted.vx - wanted.vy + turn;

            double largest = Math.max(MAX_SPEED, Math.max(
                    Math.max(Math.abs(fl), Math.abs(fr)),
                    Math.max(Math.abs(bl), Math.abs(br))));
            frontLeft.setTargetPower(fl / largest);
            frontRight.setTargetPower(fr / largest);
            backLeft.setTargetPower(bl / largest);
            backRight.setTargetPower(br / largest);
        }

        @Override
        public void writeActuators() {
            frontLeft.flush(dt);
            frontRight.flush(dt);
            backLeft.flush(dt);
            backRight.flush(dt);
        }

        void stop() {
            MotorShutdown.stopAll(frontLeft, frontRight, backLeft, backRight);
        }
    }
    // doc:end

    // doc:begin odometry
    static final class Odometry implements Subsystem {
        static final int ID = 2;
        private final GoBildaPinpointDriver pinpoint;
        private final PoseEstimator estimator = new PoseEstimator();
        private final Pose2d raw = new Pose2d();
        private final Pose2d pose = new Pose2d();
        private final ChassisSpeeds fieldSpeed = new ChassisSpeeds();
        private final ChassisSpeeds robotSpeed = new ChassisSpeeds();
        private final Pose2d start = new Pose2d();
        private boolean startWanted;
        private boolean ready;

        Odometry(GoBildaPinpointDriver pinpoint) {
            this.pinpoint = pinpoint;
            pinpoint.setOffsets(-84.0, -168.0, DistanceUnit.MM); // measure yours
            pinpoint.setEncoderResolution(
                    GoBildaPinpointDriver.GoBildaOdometryPods.goBILDA_4_BAR_POD);
            pinpoint.setEncoderDirections(
                    GoBildaPinpointDriver.EncoderDirection.FORWARD,
                    GoBildaPinpointDriver.EncoderDirection.FORWARD);
            pinpoint.resetPosAndIMU(); // the robot must stand still
        }

        @Override
        public int subsystemId() {
            return ID;
        }

        void startAt(Pose2d fieldPose) {
            start.copyFrom(fieldPose);
            startWanted = true;
            ready = false;
        }

        /** True once the Pinpoint works and the start position is set. */
        boolean isReady() {
            return ready;
        }

        @Override
        public void readSensors(double dtSeconds) {
            pinpoint.update();
            boolean works = pinpoint.getDeviceStatus()
                    == GoBildaPinpointDriver.DeviceStatus.READY;
            if (!ready && !works) {
                return; // it is still measuring its gyro
            }
            raw.set(pinpoint.getPosX(DistanceUnit.METER),
                    pinpoint.getPosY(DistanceUnit.METER),
                    pinpoint.getHeading(AngleUnit.RADIANS));
            if (startWanted) {
                estimator.resetPose(start, raw);
                startWanted = false;
            }
            ready = true;
            fieldSpeed.set(pinpoint.getVelX(DistanceUnit.METER),
                    pinpoint.getVelY(DistanceUnit.METER),
                    pinpoint.getHeadingVelocity(UnnormalizedAngleUnit.RADIANS));
            fieldSpeed.fieldToRobotInto(raw.heading, robotSpeed);
            estimator.updateOdometry(raw.x, raw.y, raw.heading,
                    robotSpeed.vx, robotSpeed.vy, robotSpeed.omega, dtSeconds);
            estimator.getEstimatedPoseInto(pose);
        }

        Pose2d pose() {
            return pose;
        }

        ChassisSpeeds robotSpeed() {
            return robotSpeed;
        }
    }
    // doc:end

    // doc:begin robot
    static final class Robot {
        final MecanumDrive drive;
        final Odometry odometry;
        final PowerBudgeter power = new PowerBudgeter(false);

        Robot(HardwareMap map, KodiScheduler scheduler) {
            LynxHubManager hubs = new LynxHubManager(map, false);
            drive = new MecanumDrive(
                    motor(map, "frontLeft", DcMotorSimple.Direction.REVERSE, power),
                    motor(map, "frontRight", DcMotorSimple.Direction.FORWARD, power),
                    motor(map, "backLeft", DcMotorSimple.Direction.REVERSE, power),
                    motor(map, "backRight", DcMotorSimple.Direction.FORWARD, power));
            odometry = new Odometry(map.get(GoBildaPinpointDriver.class, "pinpoint"));

            scheduler.setBulkCacheHook(hubs::clearBulkCaches);
            scheduler.setPowerBudgetHook(dt -> power.update(hubs));
            scheduler.registerSubsystems(odometry, drive);
        }

        private static CachedMotor motor(HardwareMap map, String name,
                DcMotorSimple.Direction direction, PowerBudgeter power) {
            CachedMotor motor = new CachedMotor(map.get(DcMotorEx.class, name),
                    PowerBudgeter.PriorityTier.DRIVETRAIN, power,
                    PowerBudgeter.DEFAULT_MAX_SLEW_PER_SEC);
            motor.configure(direction, DcMotor.RunMode.RUN_WITHOUT_ENCODER,
                    DcMotor.ZeroPowerBehavior.BRAKE);
            return motor;
        }
    }
    // doc:end

    // doc:begin teleop
    abstract static class DriveTeleOp extends KodiOpMode {
        private final ChassisSpeeds sticks = new ChassisSpeeds();
        private Robot robot;

        @Override
        protected void onInit() {
            robot = new Robot(hardwareMap, getScheduler());
        }

        @Override
        protected void onLoop(double dtSeconds) {
            double forward = MathUtil.deadband(-gamepad1.left_stick_y, 0.05);
            double left = MathUtil.deadband(-gamepad1.left_stick_x, 0.05);
            double turn = MathUtil.deadband(-gamepad1.right_stick_x, 0.05);
            sticks.set(1.5 * forward, 1.5 * left, 4.0 * turn);
            robot.drive.setSpeeds(sticks);

            telemetryCompact.beginTick();
            telemetryCompact.addPose2d("Position", robot.odometry.pose());
            telemetryCompact.commitTick();
        }

        @Override
        protected void onStop() {
            if (robot != null) {
                robot.drive.stop();
            }
        }
    }
    // doc:end

    // doc:begin followpath
    static final class FollowPath implements Command {
        private final PursuitFollower follower = new PursuitFollower();
        private final ChassisSpeeds wanted = new ChassisSpeeds();
        private final MecanumDrive drive;
        private final Odometry odometry;
        private final KodiPathChain path;
        private final KodiScheduler scheduler;

        FollowPath(MecanumDrive drive, Odometry odometry,
                KodiPathChain path, KodiScheduler scheduler) {
            this.drive = drive;
            this.odometry = odometry;
            this.path = path;
            this.scheduler = scheduler;
        }

        @Override
        public int requirementsMask() {
            return drive.requirementMask();
        }

        @Override
        public void init() {
            follower.start(path);
        }

        @Override
        public void execute(double dtSeconds) {
            follower.update(odometry.pose(), odometry.robotSpeed(),
                    dtSeconds, scheduler, wanted);
            drive.setSpeeds(wanted);
        }

        @Override
        public boolean isFinished() {
            return follower.isFinished();
        }

        @Override
        public void end(boolean interrupted) {
            follower.cancel();
            wanted.clear();
            drive.setSpeeds(wanted);
        }
    }
    // doc:end

    // doc:begin auto
    abstract static class FirstAuto extends KodiOpMode {
        private final Pose2d start = Pose2d.of(0.30, 0.60, 0.0);
        private Robot robot;
        private Command routine;

        @Override
        protected void onInit() {
            robot = new Robot(hardwareMap, getScheduler());

            PathConstraints limits = new PathConstraints();
            limits.maxVelMPerS = 0.8; // slow for the first runs
            KodiPathChain path = KodiPathChain.builder(start)
                    .withConstraints(limits)
                    .hermiteQuinticTo(
                            Vec2d.of(1.50, 1.20), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                    .withConstantHeading(0.0)
                    .build();
            routine = Commands.sequence(
                    Commands.waitUntil(robot.odometry::isReady),
                    new FollowPath(robot.drive, robot.odometry, path, getScheduler()));
        }

        @Override
        protected void onStart() {
            robot.odometry.startAt(start);
            getScheduler().schedule(routine);
        }

        @Override
        protected void onStop() {
            if (robot != null) {
                robot.drive.stop();
            }
        }
    }
    // doc:end

    // doc:begin wait
    static final class WaitSeconds implements Command {
        private final double seconds;
        private double elapsed;

        WaitSeconds(double seconds) {
            this.seconds = seconds;
        }

        @Override
        public void init() {
            elapsed = 0.0;
        }

        @Override
        public void execute(double dtSeconds) {
            elapsed += dtSeconds;
        }

        @Override
        public boolean isFinished() {
            return elapsed >= seconds;
        }
    }
    // doc:end

    // doc:begin followtank
    static final class FollowTankPath implements Command {
        private final TankFollower follower = new TankFollower();
        private final ChassisSpeeds wanted = new ChassisSpeeds();
        private final Drive drive;
        private final Odometry odometry;
        private final KodiPathChain path;
        private final KodiScheduler scheduler;

        FollowTankPath(Drive drive, Odometry odometry,
                KodiPathChain path, KodiScheduler scheduler) {
            TankFollower.requireDrivable(path); // finds a wrong heading already in INIT
            this.drive = drive;
            this.odometry = odometry;
            this.path = path;
            this.scheduler = scheduler;
        }

        @Override
        public int requirementsMask() {
            return drive.requirementMask();
        }

        @Override
        public void init() {
            follower.start(path);
        }

        @Override
        public void execute(double dtSeconds) {
            follower.update(odometry.pose(), odometry.robotSpeed(),
                    dtSeconds, scheduler, wanted);
            drive.setSpeeds(wanted);
        }

        @Override
        public boolean isFinished() {
            return follower.isFinished();
        }

        @Override
        public void end(boolean interrupted) {
            follower.cancel();
            wanted.clear();
            drive.setSpeeds(wanted);
        }
    }
    // doc:end

    // doc:begin tankturn
    static final class TurnTank implements Command {
        private final TankFollower follower = new TankFollower();
        private final ChassisSpeeds wanted = new ChassisSpeeds();
        private final Drive drive;
        private final Odometry odometry;
        private final double headingRad;
        private final PathConstraints limits;

        TurnTank(Drive drive, Odometry odometry, double headingRad,
                PathConstraints limits) {
            this.drive = drive;
            this.odometry = odometry;
            this.headingRad = headingRad;
            this.limits = limits;
        }

        @Override
        public int requirementsMask() {
            return drive.requirementMask();
        }

        @Override
        public void init() {
            follower.startTurn(headingRad, limits);
        }

        @Override
        public void execute(double dtSeconds) {
            follower.update(odometry.pose(), odometry.robotSpeed(),
                    dtSeconds, null, wanted);
            drive.setSpeeds(wanted);
        }

        @Override
        public boolean isFinished() {
            return follower.isFinished();
        }

        @Override
        public void end(boolean interrupted) {
            follower.cancel();
            wanted.clear();
            drive.setSpeeds(wanted);
        }
    }
    // doc:end

    @Test
    public void aTankDrivesOutBackAndTurns() {
        CachedMotor frontLeft = noMotor();
        CachedMotor frontRight = noMotor();
        CachedMotor backLeft = noMotor();
        CachedMotor backRight = noMotor();
        // doc:begin tankdrive
        // Subsystem number, then the top speeds you measured: forward (m/s) and turning (rad/s).
        TankDrive drive = new TankDrive(1, 1.8, 6.0,
                new CachedMotor[] {frontLeft, backLeft},
                new CachedMotor[] {frontRight, backRight});
        // doc:end
        FakePinpoint pinpoint = new FakePinpoint();
        Odometry odometry = new Odometry(pinpoint);
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystems(odometry, drive);
        // doc:begin tankpath
        Pose2d start = Pose2d.of(0.30, 0.60, 0.0);
        KodiPathChain path = KodiPathChain.builder(start)
                .hermiteQuinticTo(
                        Vec2d.of(1.50, 1.20), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                .lineTo(Vec2d.of(0.80, 1.20)).withBackwardsHeading()
                .build();
        Command routine = Commands.sequence(
                Commands.waitUntil(odometry::isReady),
                new FollowTankPath(drive, odometry, path, scheduler),
                new TurnTank(drive, odometry, Math.toRadians(90), PathConstraints.DEFAULT));
        // doc:end
        odometry.startAt(start);
        scheduler.schedule(routine);
        ChassisSpeeds moving = new ChassisSpeeds();
        for (double time = 0.0; scheduler.isScheduled(routine); time += 0.01) {
            assertTrue("the routine did not end", time < 12.0);
            scheduler.tick(0.01);
            drive.getSpeedsInto(moving);
            pinpoint.drive(moving, 0.01);
        }
        assertEquals(0.80, odometry.pose().x, 0.04);
        assertEquals(1.20, odometry.pose().y, 0.04);
        assertEquals(0.0, MathUtil.angleDiffRad(Math.PI / 2, odometry.pose().heading), 0.05);
        assertEquals(0.0, frontLeft.getLastAppliedPower(), 0.0);
        assertEquals(0.0, backRight.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aBlockedRobotGivesUpInTime() {
        MecanumDrive drive = new MecanumDrive(noMotor(), noMotor(), noMotor(), noMotor());
        Odometry odometry = new Odometry(new FakePinpoint());
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystems(odometry, drive);
        Pose2d start = Pose2d.of(0.30, 0.60, 0.0);
        odometry.startAt(start);
        KodiPathChain path = KodiPathChain.builder(start).lineTo(Vec2d.of(1.5, 0.6)).build();
        FollowPath follow = new FollowPath(drive, odometry, path, scheduler);
        // doc:begin timelimit
        Command drivePath = Commands.race(follow, new WaitSeconds(4.0));
        scheduler.schedule(drivePath);
        // doc:end
        for (int i = 0; i < 395; i++) {
            scheduler.tick(0.01);
        }
        assertTrue(scheduler.isScheduled(drivePath));
        assertTrue(drive.wanted.vx > 0.0);
        for (int i = 0; i < 10; i++) {
            scheduler.tick(0.01);
        }
        assertFalse(scheduler.isScheduled(drivePath));
        assertEquals(0.0, drive.wanted.vx, 0.0);
    }

    private static CachedMotor noMotor() {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
    }

    /** Lets {@link DocWorkshopTest} see what a drive was asked to do. */
    static ChassisSpeeds wantedBy(MecanumDrive drive) {
        return drive.wanted;
    }

    // doc:begin pctest
    public static class MecanumDriveTest {
        private static CachedMotor noMotor() {
            return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        }

        @Test
        public void strafingLeftTurnsTheWheelsInPairs() {
            CachedMotor fl = noMotor();
            CachedMotor fr = noMotor();
            CachedMotor bl = noMotor();
            CachedMotor br = noMotor();
            MecanumDrive drive = new MecanumDrive(fl, fr, bl, br);
            KodiScheduler scheduler = new KodiScheduler();
            scheduler.registerSubsystem(drive);

            drive.setSpeeds(ChassisSpeeds.of(0.0, MecanumDrive.MAX_SPEED, 0.0));
            scheduler.tick(0.02);

            assertEquals(-1.0, fl.getLastAppliedPower(), 1.0e-9);
            assertEquals(1.0, fr.getLastAppliedPower(), 1.0e-9);
            assertEquals(1.0, bl.getLastAppliedPower(), 1.0e-9);
            assertEquals(-1.0, br.getLastAppliedPower(), 1.0e-9);
        }
    }
    // doc:end

    /** A Pinpoint whose wheels stand where the test says, starting at zero like after a reset. */
    static final class FakePinpoint extends GoBildaPinpointDriver {
        final Pose2d at = new Pose2d();
        private final ChassisSpeeds speed = new ChassisSpeeds();
        int updatesUntilReady;

        FakePinpoint() {
            super((I2cDeviceSynchSimple) Proxy.newProxyInstance(
                    DocLessonsTest.class.getClassLoader(),
                    new Class<?>[] {I2cDeviceSynchSimple.class},
                    (proxy, method, arguments) -> {
                        Class<?> type = method.getReturnType();
                        if (type == boolean.class) {
                            return false;
                        }
                        if (type == int.class) {
                            return 0;
                        }
                        return type == byte[].class ? new byte[64] : null;
                    }), true);
        }

        void drive(ChassisSpeeds robotSpeeds, double dt) {
            robotSpeeds.robotToFieldInto(at.heading, speed);
            at.set(at.x + speed.vx * dt, at.y + speed.vy * dt, at.heading + speed.omega * dt);
        }

        @Override
        public void update() {
            updatesUntilReady--;
        }

        @Override
        public DeviceStatus getDeviceStatus() {
            return updatesUntilReady < 0 ? DeviceStatus.READY : DeviceStatus.CALIBRATING;
        }

        @Override
        public double getPosX(DistanceUnit unit) {
            return updatesUntilReady < 0 ? unit.fromMeters(at.x) : Double.NaN;
        }

        @Override
        public double getPosY(DistanceUnit unit) {
            return unit.fromMeters(at.y);
        }

        @Override
        public double getHeading(AngleUnit unit) {
            return unit.fromRadians(at.heading);
        }

        @Override
        public double getVelX(DistanceUnit unit) {
            return unit.fromMeters(speed.vx);
        }

        @Override
        public double getVelY(DistanceUnit unit) {
            return unit.fromMeters(speed.vy);
        }

        @Override
        public double getHeadingVelocity(UnnormalizedAngleUnit unit) {
            return unit.fromRadians(speed.omega);
        }
    }

    @Test
    public void theLessonAutoReachesItsEndFromAnyStartHeading() {
        for (double heading : new double[] {0.0, Math.PI / 2, Math.PI}) {
            FakePinpoint pinpoint = new FakePinpoint();
            pinpoint.updatesUntilReady = 20;
            Odometry odometry = new Odometry(pinpoint);
            MecanumDrive drive = new MecanumDrive(noMotor(), noMotor(), noMotor(), noMotor());
            KodiScheduler scheduler = new KodiScheduler();
            scheduler.registerSubsystems(odometry, drive);
            Pose2d start = Pose2d.of(0.30, 0.60, heading);
            int[] reached = {0};
            KodiPathChain path = KodiPathChain.builder(start)
                    .hermiteQuinticTo(
                            Vec2d.of(1.50, 1.20), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                    .withConstantHeading(heading)
                    .onDistanceRemaining(0.4, Commands.runOnce(() -> reached[0]++))
                    .build();
            odometry.startAt(start);
            Command follow = Commands.sequence(
                    Commands.waitUntil(odometry::isReady),
                    new FollowPath(drive, odometry, path, scheduler));
            scheduler.schedule(follow);
            for (int i = 0; i < 15; i++) {
                scheduler.tick(0.01);
                assertFalse(odometry.isReady());
                assertEquals(0.0, drive.wanted.vx, 0.0);
            }
            double time = 0.0;
            while (scheduler.isScheduled(follow)) {
                scheduler.tick(0.01);
                pinpoint.drive(drive.wanted, 0.01);
                time += 0.01;
                assertTrue("the path did not end", time < 10.0);
            }
            assertEquals(1.50, odometry.pose().x, 0.04);
            assertEquals(1.20, odometry.pose().y, 0.04);
            assertEquals(0.0, MathUtil.angleDiffRad(heading, odometry.pose().heading), 0.05);
            assertEquals(1, reached[0]);
        }
    }

    @Test
    public void commandsRunTogetherAndRace() {
        int[] done = {0};
        boolean[] ready = {false};
        Command openClaw = Commands.runOnce(() -> done[0]++);
        Command raiseArm = Commands.waitUntil(() -> ready[0]);
        boolean[] stuck = {false};
        KodiScheduler scheduler = new KodiScheduler();
        // doc:begin groups
        Command prepare = Commands.parallel(openClaw, raiseArm); // ends when both ended
        Command orGiveUp = Commands.race(
                prepare,
                Commands.waitUntil(() -> stuck[0]));             // ends with the first one
        scheduler.schedule(orGiveUp);
        // doc:end
        scheduler.tick(0.02);
        assertEquals(1, done[0]);
        assertTrue(scheduler.isScheduled(orGiveUp));
        stuck[0] = true;
        scheduler.tick(0.02);
        assertFalse(scheduler.isScheduled(orGiveUp));
    }

    @Test
    public void aDefaultCommandFillsTheGaps() {
        MecanumDrive drive = new MecanumDrive(noMotor(), noMotor(), noMotor(), noMotor());
        ChassisSpeeds sticks = ChassisSpeeds.of(1.0, 0.0, 0.0);
        KodiScheduler scheduler = new KodiScheduler();
        // doc:begin default
        Command driveWithSticks = Commands.run(
                () -> drive.setSpeeds(sticks), drive.requirementMask());
        scheduler.setDefaultCommand(drive, driveWithSticks);
        // doc:end
        scheduler.tick(0.02);
        assertEquals(1.0, drive.wanted.vx, 0.0);
        Command other = Commands.idle(drive.requirementMask());
        scheduler.schedule(other);
        assertFalse(scheduler.isScheduled(driveWithSticks));
        scheduler.cancel(other);
        scheduler.tick(0.02);
        assertTrue(scheduler.isScheduled(driveWithSticks));
    }

    @Test
    public void pathsStartCommandsOnTheWay() {
        int[] calls = {0};
        Command lowerArm = Commands.runOnce(() -> calls[0]++);
        Command openClaw = Commands.runOnce(() -> calls[0] += 10);
        // doc:begin events
        KodiPathChain path = KodiPathChain.builder(Pose2d.of(0.0, 0.0, 0.0))
                .lineTo(Vec2d.of(1.20, 0.0))
                .onProgress(0.5, lowerArm)            // halfway along the curve
                .onDistanceRemaining(0.10, openClaw)  // 10 cm before the end
                .build();
        // doc:end
        KodiScheduler scheduler = new KodiScheduler();
        PursuitFollower follower = new PursuitFollower();
        Pose2d pose = new Pose2d();
        ChassisSpeeds speed = new ChassisSpeeds();
        follower.start(path);
        for (int i = 0; i < 600 && !follower.isFinished(); i++) {
            follower.update(pose, speed, 0.01, scheduler, speed);
            pose.x += speed.vx * 0.01;
            pose.y += speed.vy * 0.01;
        }
        assertTrue(follower.isFinished());
        assertEquals(11, calls[0]);
    }

    @Test
    public void theInnerPartsOfTheFollowerWorkAlone() {
        // doc:begin curves
        QuinticBezier curve = QuinticBezier.fromWaypointsAutoC2(
                Vec2d.of(0.0, 0.0), Vec2d.of(2.0, 0.0),   // start and its direction
                Vec2d.of(1.5, 1.0), Vec2d.of(2.0, 0.0));  // end and its direction
        ArcLengthTable table = new ArcLengthTable(curve);

        Vec2d robot = Vec2d.of(0.80, 0.70);
        double t = table.projectGlobal(curve, robot);     // closest point on the curve
        double left = table.totalLength() - table.sAtT(t); // meters still to drive

        GuidedVectorField field = new GuidedVectorField();
        Vec2d direction = new Vec2d();
        field.computeInto(curve, t, robot, 2.5, direction); // which way to drive
        double speed = new VelocityEnvelope()
                .computeTargetSpeed(curve, table, t, new PathConstraints(), 0.0);
        // doc:end
        assertTrue(t > 0.3 && t < 0.8);
        assertTrue(left > 0.5 && left < table.totalLength());
        assertEquals(1.0, direction.norm(), 1.0e-9);
        assertTrue("left of the path, so it steers back to the right",
                field.getLastSignedCrossTrackError() > 0.0);
        assertTrue(speed > 0.0 && speed <= 1.85);
    }

    @Test
    public void aCameraMovesThePositionALittle() {
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(1.0, 1.0, 0.0));
        for (int i = 0; i < 20; i++) {
            estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.02);
        }
        // doc:begin vision
        VisionMeasurement seen = new VisionMeasurement();
        seen.set(1.05, 1.00, 0.0,  // position on the field from the camera
                0.05,              // age of the picture, seconds
                1.5, 1.2,          // tag size in percent, distance in meters
                20, true);         // tag number, usable
        boolean used = estimator.fuseVision(seen, 0.0, 1.0);
        // doc:end
        assertTrue(used);
        double moved = estimator.getEstimatedPose().x - 1.0;
        assertTrue("moved " + moved, moved > 0.0 && moved <= 0.015 + 1.0e-9);
    }

    @Test
    public void aServoStaysInsideItsLimits() {
        // doc:begin servo
        CachedServo claw = new CachedServo(null, 0.10, 0.80, false); // null: no real servo
        claw.setTargetPosition(1.0);
        claw.flush();
        // the servo gets 0.80, because that is its upper limit
        // doc:end
        assertEquals(0.80, claw.getLastWrittenPosition(), 1.0e-9);
    }

    @Test
    public void lowBatteryStopsTheHelpersFirst() {
        // doc:begin battery
        PowerBudgeter power = new PowerBudgeter();
        power.update(9.5); // volts
        double drive = power.getTierScale(PowerBudgeter.PriorityTier.DRIVETRAIN); // 0.55
        double helper = power.getTierScale(PowerBudgeter.PriorityTier.AUXILIARY); // 0.0
        // doc:end
        assertEquals(0.55, drive, 0.0);
        assertEquals(0.0, helper, 0.0);
        power.update(10.1);
        assertTrue(power.isLoadShedActive());
        power.update(10.2);
        assertFalse(power.isLoadShedActive());
    }

    @Test
    public void aSpinFindsThePodOffsets() {
        // doc:begin spin
        DeadWheelSpinCalibrator calibrator = new DeadWheelSpinCalibrator();
        for (int i = 1; i <= 200; i++) {
            double turned = i * 0.10;             // heading since the start, radians
            double forwardPod = -0.060 * turned;  // what this pod measured, meters
            double strafePod = -0.120 * turned;
            calibrator.recordSpinSample(turned, forwardPod, strafePod);
        }
        DeadWheelSpinCalibrator.SpinCalibrationResult result = calibrator.solveSpinRegression();
        // result.yFwdOffset is 0.060 and result.xStrafeOffset is -0.120
        // doc:end
        assertTrue(result.regressionPassed);
        assertEquals(0.060, result.yFwdOffset, 1.0e-9);
        assertEquals(-0.120, result.xStrafeOffset, 1.0e-9);
    }

    @Test
    public void forwardIsAlwaysAwayFromTheDriver() {
        MecanumDrive drive = new MecanumDrive(noMotor(), noMotor(), noMotor(), noMotor());
        ChassisSpeeds sticks = ChassisSpeeds.of(1.0, 0.0, 0.0);
        ChassisSpeeds robotSpeeds = new ChassisSpeeds();
        ChassisSpeeds onField = new ChassisSpeeds();
        for (double heading : new double[] {0.0, 1.0, Math.PI / 2, -2.5}) {
            // doc:begin fieldcentric
            double awayFromDriver = Math.toRadians(90.0); // you look toward +y
            sticks.fieldToRobotInto(heading - awayFromDriver, robotSpeeds);
            drive.setSpeeds(robotSpeeds);
            // doc:end
            drive.wanted.robotToFieldInto(heading, onField);
            assertEquals(0.0, onField.vx, 1.0e-9);
            assertEquals(1.0, onField.vy, 1.0e-9);
        }
    }

    @Test
    public void inputsAreShaped() {
        // doc:begin shaping
        double small = MathUtil.deadband(0.04, 0.05);         // 0.0: stick noise is ignored
        double gentle = MathUtil.cubicCurve(0.5, 0.05, 0.8);  // softer around the middle
        double turn = MathUtil.angleDiffRad(
                Math.toRadians(-170.0), Math.toRadians(170.0)); // +20 degrees, the short way
        // doc:end
        assertEquals(0.0, small, 0.0);
        assertTrue(gentle > 0.0 && gentle < 0.5);
        assertEquals(20.0, Math.toDegrees(turn), 1.0e-9);
    }
}
