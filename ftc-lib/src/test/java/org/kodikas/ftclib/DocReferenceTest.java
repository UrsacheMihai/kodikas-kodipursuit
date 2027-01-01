package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.AnalogInput;
import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.DistanceSensor;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntSupplier;
import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.kodikas.ftclib.calibration.CameraExtrinsicSolver;
import org.kodikas.ftclib.calibration.CameraMountSolver;
import org.kodikas.ftclib.calibration.DriftCompensatedSpinSolver;
import org.kodikas.ftclib.calibration.DynamicSotmCalibrator;
import org.kodikas.ftclib.calibration.ImuYawScalarCalibrator;
import org.kodikas.ftclib.calibration.KinematicArcCameraSolver;
import org.kodikas.ftclib.calibration.OdometryScaleAndSkewSolver;
import org.kodikas.ftclib.calibration.OriginReconciliationSolver;
import org.kodikas.ftclib.calibration.TurretAimCalibrator;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Trigger;
import org.kodikas.ftclib.drive.Drive;
import org.kodikas.ftclib.drive.HolonomicDrive;
import org.kodikas.ftclib.drive.SwerveDrive;
import org.kodikas.ftclib.drive.SwerveModule;
import org.kodikas.ftclib.drive.SwerveSteering;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.FakeDistanceSensor;
import org.kodikas.ftclib.hardware.FakeMotor;
import org.kodikas.ftclib.hardware.FakeRobot;
import org.kodikas.ftclib.hardware.FakeServo;
import org.kodikas.ftclib.hardware.KodiOpMode;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.hardware.ServoSteering;
import org.kodikas.ftclib.hardware.TelemetryCompact;
import org.kodikas.ftclib.logging.DataLog;
import org.kodikas.ftclib.mechanism.Arm;
import org.kodikas.ftclib.mechanism.Lift;
import org.kodikas.ftclib.mechanism.PidController;
import org.kodikas.ftclib.pursuit.CubicBezier;
import org.kodikas.ftclib.pursuit.HeadingController;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.KodiPathSegment;
import org.kodikas.ftclib.pursuit.PathConstraints;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.GaussLegendre;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Twist2d;
import org.kodikas.ftclib.math.Vec2d;

/**
 * Holds the code examples of the class pages in {@code ftc-lib/docs}. They compile and run here.
 * {@link DocExamplesTest} compares the pages with them.
 */
public class DocReferenceTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    // doc:begin datalog
    abstract static class LoggedTeleOp extends KodiOpMode {
        File logFolder = DataLog.ROBOT_FOLDER;
        DataLog log;
        double wantedSpeed;
        String mode = "WAIT";

        @Override
        protected void onInit() {
            log = new DataLog("teleop")
                    .addNumber("wanted_mps", () -> wantedSpeed)
                    .addFlag("fast", () -> gamepad1.a)
                    .addText("mode", () -> mode);
        }

        @Override
        protected void onLoop(double dtSeconds) {
            wantedSpeed = -gamepad1.left_stick_y * (gamepad1.a ? 1.5 : 0.8);
            mode = wantedSpeed == 0.0 ? "WAIT" : "DRIVE";
            log.record(getLastElapsedSeconds());   // every loop, after your own code
        }

        @Override
        protected void onStop() {
            // Stop the motors first, then save.
            if (log != null) {
                log.save(logFolder);
            }
        }
    }
    // doc:end

    @Test
    public void anOpModeWritesItsLogAfterStop() throws Exception {
        LoggedTeleOp opMode = new LoggedTeleOp() { };
        opMode.gamepad1 = new Gamepad();
        opMode.logFolder = folder.newFolder();
        opMode.initialize();
        opMode.startMatch();
        opMode.gamepad1.left_stick_y = -1.0f;
        opMode.gamepad1.a = true;
        for (int i = 0; i < 100; i++) {
            opMode.tickLoop(0.02);
        }
        opMode.stopMatch();
        File file = new File(opMode.logFolder, "teleop_1.csv");
        for (int i = 0; i < 500 && !file.isFile(); i++) {
            Thread.sleep(10);
        }
        try (java.util.Scanner lines = new java.util.Scanner(file, "UTF-8")) {
            assertEquals("time_s,wanted_mps,fast,mode", lines.nextLine());
            assertEquals("0.02,1.5,1,DRIVE", lines.nextLine());
        }
        assertEquals(40, opMode.log.getRowCount(), 1);
    }

    @Test
    public void theGyroCheckFindsDriftAndScale() {
        // doc:begin gyro
        ImuYawScalarCalibrator gyro = new ImuYawScalarCalibrator();

        // 1. The robot stands still. Record time and heading in every loop, at least 10 s long.
        for (int i = 0; i <= 600; i++) {
            double seconds = i * 0.02;
            gyro.recordStaticSample(seconds, 0.0001 * seconds);
        }
        double drift = gyro.evaluateStaticAudit().staticBiasRadPerSec;

        // 2. Turn exactly 5 times to the left, then exactly 5 times to the right.
        double leftTurn = Math.toRadians(5 * 360 * 0.99);    // what the gyro counted
        double rightTurn = Math.toRadians(-5 * 360 * 0.99);
        ImuYawScalarCalibrator.YawScalarResult result =
                gyro.solveBidirectional(1.0, 5, leftTurn, 20.0, rightTurn, 20.0, drift);
        // This gyro counts 1 % too little, so result.combinedScalar is about 1.01
        // doc:end
        assertTrue(result.staticAuditPassed);
        assertTrue(result.scalarPassed);
        assertEquals(1.0101, result.combinedScalar, 0.001);
    }

    @Test
    public void pushesAlongTheWallFindTheScale() {
        // doc:begin scale
        OdometryScaleAndSkewSolver odometry = new OdometryScaleAndSkewSolver();

        // 1. Push the robot 200 mm forward, then 200 mm to the left. This finds the directions.
        odometry.recordForwardAxisPush(3980, 12);
        odometry.recordStrafeAxisPush(-9, 3975);

        // 2. Slide it 2400 mm along a wall, there and back, in both directions.
        double turned = 0.0;       // how much the heading changed on the way, radians
        double largestTurn = 0.001;
        odometry.recordForwardWallRun(2400, 47760, 0, turned, largestTurn);
        odometry.recordForwardWallRun(-2400, -47760, 0, turned, largestTurn);
        odometry.recordStrafeWallRun(2400, 0, 47760, turned, largestTurn);
        odometry.recordStrafeWallRun(-2400, 0, -47760, turned, largestTurn);

        OdometryScaleAndSkewSolver.ScaleAndSkewResult result = odometry.solve();
        // result.ticksPerMmMean is 19.9. If result.passed is false, result.faultCode says why.
        // doc:end
        assertTrue(result.faultCode.toString(), result.passed);
        assertEquals(19.9, result.ticksPerMmMean, 1.0e-6);
        assertFalse(result.requiresSoftwareDeskew);
    }

    @Test
    public void twoSpinsFindTheOffsets() {
        // doc:begin bothspins
        DriftCompensatedSpinSolver spins = new DriftCompensatedSpinSolver();
        double step = 0.02;              // radians per loop

        for (int i = 0; i <= 900; i++) { // about 3 turns to the left
            spins.recordTick(i * 0.02, i * step, i == 0 ? 0 : -60 * step, i == 0 ? 0 : -120 * step);
        }
        spins.latchCurrentAsCcw();       // keep this spin

        spins.reset();
        for (int i = 0; i <= 900; i++) { // the same to the right
            spins.recordTick(i * 0.02, -i * step, i == 0 ? 0 : 60 * step, i == 0 ? 0 : 120 * step);
        }
        spins.latchCurrentAsCw();

        DriftCompensatedSpinSolver.BidirectionalSpinResult result = spins.solveBidirectional();
        // result.yFwdRotMm is 60 and result.xStrafeRotMm is -120
        // doc:end
        assertTrue(result.passed);
        assertEquals(60.0, result.yFwdRotMm, 0.01);
        assertEquals(-120.0, result.xStrafeRotMm, 0.01);
    }

    @Test
    public void cornerStopsFindTheMiddle() {
        // doc:begin middle
        OriginReconciliationSolver middle = new OriginReconciliationSolver();
        middle.reset(0.0);               // the robot starts in the corner, heading 0

        // Turn the robot by 90 degrees each time and push it back into the same corner.
        // Millimeters: what the odometry says, then where the middle of the robot really is.
        middle.recordCornerStop(Math.toRadians(90), 215, 235, 225, 225, false);
        middle.recordCornerStop(Math.toRadians(180), 205, 225, 225, 225, false);
        middle.recordCornerStop(Math.toRadians(270), 215, 215, 225, 225, false);
        middle.recordCornerStop(0.0, 225, 225, 225, 225, true);  // back to the first heading

        OriginReconciliationSolver.Result result = middle.solve(60, -120);
        // The robot turns around a point result.dxCorMm = 10 mm in front of its middle.
        // Use result.yFwdGeomMm and result.xStrGeomMm as the pod offsets.
        // doc:end
        assertTrue(result.passed);
        assertEquals(10.0, result.dxCorMm, 1.0e-6);
        assertEquals(0.0, result.dyCorMm, 1.0e-6);
        assertEquals(60.0, result.yFwdGeomMm, 1.0e-6);
        assertEquals(-110.0, result.xStrGeomMm, 1.0e-6);
    }

    @Test
    public void picturesFindAFixedCamera() {
        double tilt = Math.toRadians(20.0);
        // doc:begin fixedcamera
        CameraMountSolver camera = new CameraMountSolver();

        // Look at the tags from both sides. Record every tag in every picture.
        double[][] robots = {{1.0, 0.3, 0.0}, {1.0, -0.3, 0.2}, {4.0, 0.3, Math.PI}, {4.0, -0.3, 2.9}};
        double[][] tags = {{2.5, 0.4, 1.2}, {2.5, -0.4, 1.2}, {2.5, 0.0, 0.9}};
        for (double[] robot : robots) {
            for (double[] tag : tags) {
                double[] seen = picture(robot, tag);   // right, down and forward from the camera
                camera.record(robot[0], robot[1], robot[2], tag[0], tag[1], tag[2], seen[0], seen[1], seen[2]);
            }
        }

        // Start from what you measured with a ruler: forward, left, height, tilt, yaw.
        CameraMountSolver.Result mount = camera.solve(0.10, 0.0, 0.25, Math.toRadians(15), 0.0);
        // mount.forwardM is 0.12, mount.heightM is 0.30 and mount.pitchRad is 0.349, which is 20 degrees
        // doc:end
        assertTrue(mount.solved);
        assertEquals(0.12, mount.forwardM, 1.0e-4);
        assertEquals(0.30, mount.heightM, 1.0e-4);
        assertEquals(tilt, mount.pitchRad, 1.0e-4);
        assertEquals(1.0, mount.distanceScale, 1.0e-4);
    }

    /** What a camera 0.12 m forward and 0.30 m high with a tilt of 20 degrees sees. */
    private static double[] picture(double[] robot, double[] tag) {
        double dx = tag[0] - robot[0];
        double dy = tag[1] - robot[1];
        double forward = dx * Math.cos(robot[2]) + dy * Math.sin(robot[2]) - 0.12;
        double left = -dx * Math.sin(robot[2]) + dy * Math.cos(robot[2]);
        double up = tag[2] - 0.30;
        double tilt = Math.toRadians(20.0);
        return new double[] {
            -left,
            forward * Math.sin(tilt) - up * Math.cos(tilt),
            forward * Math.cos(tilt) + up * Math.sin(tilt)
        };
    }

    @Test
    public void picturesFindATiltingCamera() {
        // doc:begin tiltcamera
        CameraExtrinsicSolver camera = new CameraExtrinsicSolver();
        camera.setTargetPitchAnglesDeg(10.0, -22.0);     // the two angles you want to use

        // The tag hangs 1.50 m in front of the robot, 0.60 m high. Try several servo positions.
        for (double servo = 0.40; servo < 0.61; servo += 0.05) {
            double tilt = 2.0 * (servo - 0.50);          // radians, as the camera reports it
            // From the camera to the tag: 1.40 m forward, 0 left, 0.35 m up.
            camera.recordObservation(servo, 1.50, 0.0, 0.60, 1.40, 0.0, 0.35, tilt);
        }

        CameraExtrinsicSolver.CameraExtrinsicResult result = camera.solve();
        // The camera sits 0.10 m forward and 0.25 m high.
        // result.aprilTagUpServoPwm is the servo position for +10 degrees.
        // doc:end
        assertTrue(result.valid);
        assertEquals(0.10, result.xCamMeters, 1.0e-9);
        assertEquals(0.25, result.zCamMeters, 1.0e-9);
        assertEquals(0.50 + Math.toRadians(10.0) / 2.0, result.aprilTagUpServoPwm, 1.0e-6);
    }

    @Test
    public void picturesFindACameraOnAHinge() {
        // doc:begin hingecamera
        KinematicArcCameraSolver camera = new KinematicArcCameraSolver();
        // Servo position to measure from, lens distance from the hinge in the CAD model
        // (forward, up), and false: trust the CAD model for that distance.
        camera.configure(0.50, 0.02, 0.03, false);

        for (double servo = 0.45; servo < 0.56; servo += 0.05) {
            double tilt = 3.0 * (servo - 0.50);
            double[] seen = hingePicture(tilt);          // right, down and forward from the camera
            camera.recordCameraSpaceObs(servo, 1.50, 0.0, 0.80, seen[0], seen[1], seen[2], tilt, 0.0, 0.17);
        }

        KinematicArcCameraSolver.ArcCameraResult result =
                camera.solve(Math.toRadians(10), Math.toRadians(-20), 0.30, 0.70);
        // The hinge is result.xHingeM = 0.15 m forward and result.zHingeM = 0.20 m high.
        // doc:end
        assertTrue(result.passed);
        assertEquals(0.15, result.xHingeM, 1.0e-6);
        assertEquals(0.20, result.zHingeM, 1.0e-6);
    }

    private static double[] hingePicture(double tilt) {
        double camX = 0.15 + 0.02 * Math.cos(tilt) - 0.03 * Math.sin(tilt);
        double camZ = 0.20 + 0.02 * Math.sin(tilt) + 0.03 * Math.cos(tilt);
        double forward = 1.50 - camX;
        double up = 0.80 - camZ;
        return new double[] {
            0.0,
            forward * Math.sin(tilt) - up * Math.cos(tilt),
            forward * Math.cos(tilt) + up * Math.sin(tilt)
        };
    }

    @Test
    public void aimingFindsTheTurret() {
        // doc:begin turret
        TurretAimCalibrator turret = new TurretAimCalibrator();
        turret.setNominalHardwareSpecs(350.0, 2.75);     // servo travel in degrees, gear ratio
        turret.setSolvePivotOffsetX(false);              // you measured where the turret turns:
        turret.setFixedTurretOffsetXMeters(0.0);         // in the middle of the robot
        turret.setFixedTurretOffsetYMeters(0.0);

        // The mark is 2 m away. Turn the robot, then aim the turret at the mark by hand:
        // once from the right side (1) and once from the left side (-1).
        double range = Math.toRadians(350.0 / 2.75);     // turret angle for the whole servo range
        for (double degrees = -30; degrees <= 30; degrees += 15) {
            double heading = Math.toRadians(degrees);
            for (int side = -1; side <= 1; side += 2) {
                double servo = 0.51 + (-heading + side * 0.004) / range;   // where you stopped
                turret.recordObservation(heading, servo, 2.0, side);
            }
        }

        TurretAimCalibrator.TurretCalibrationResult result = turret.solve();
        // result.centerPwm is 0.51: this servo position points straight ahead.
        // result.backlashHalfAngleRad is 0.004: half of the play in the gears.
        // doc:end
        assertTrue(result.valid);
        assertEquals(0.51, result.centerPwm, 1.0e-6);
        assertEquals(0.004, result.backlashHalfAngleRad, 1.0e-6);
        assertEquals(2.75, result.measuredGearRatio, 1.0e-4);
    }

    @Test
    public void movingShotsFindTheFlightTime() {
        // doc:begin movingshots
        DynamicSotmCalibrator shots = new DynamicSotmCalibrator();

        // Drive sideways at a steady speed and shoot. Measure where each shot lands.
        // Speed to the left in m/s, turning speed, and the miss in meters: plus is left.
        shots.recordStrafeShot(0.8, 0.0, 0.07);
        shots.recordStrafeShot(1.0, 0.0, 0.09);
        shots.recordStrafeShot(-0.8, 0.0, -0.09);
        shots.recordStrafeShot(-1.0, 0.0, -0.11);

        double timeInTable = 0.45;                       // seconds, for this distance
        DynamicSotmCalibrator.StrafeTofResult result = shots.solveStrafeTeff(timeInTable);
        // The shots fly 0.10 s longer than the table says: result.solvedTeffSec is 0.55.
        // They also land 1 cm to the right when the robot stands still: result.staticBiasMeters.
        // doc:end
        assertTrue(result.passed);
        assertEquals(0.55, result.solvedTeffSec, 1.0e-3);
        assertEquals(-0.01, result.staticBiasMeters, 1.0e-6);
    }

    @Test
    public void valuesGoToTheDriverStation() {
        double batteryVoltage = 12.6;
        Pose2d position = new Pose2d(1.0, 2.0, 0.0);
        TelemetryCompact telemetryCompact = new TelemetryCompact((Telemetry) null, 100);
        // doc:begin telemetry
        telemetryCompact.beginTick();
        telemetryCompact.addDouble("Battery", batteryVoltage, 1);   // 1 digit after the point
        telemetryCompact.addPose2d("Position", position);
        telemetryCompact.addBoolean("Arm ready", true);
        telemetryCompact.commitTick();
        // doc:end
        assertEquals("Battery", telemetryCompact.getSlotCaption(0));
        assertEquals("12.6", telemetryCompact.getSlotValue(0).toString());
    }

    @Test
    public void aPathConsistsOfSegments() {
        // doc:begin segments
        KodiPathChain path = KodiPathChain.builder(new Pose2d(0.5, 0.5, 0.0))
                .lineTo(new Vec2d(2.0, 0.5))
                .build();
        double meters = 0.0;
        for (int i = 0; i < path.size(); i++) {
            KodiPathSegment segment = path.getSegment(i);
            meters += segment.arcLengthTable.totalLength();
        }
        // meters is 1.5
        // doc:end
        assertEquals(1.5, meters, 1.0e-6);
    }

    @Test
    public void aCurveKnowsItsLength() {
        // doc:begin cubic
        // Start, two points that pull the curve, end.
        CubicBezier curve = new CubicBezier(
                new Vec2d(0, 0), new Vec2d(1, 0), new Vec2d(1, 1), new Vec2d(2, 1));

        Vec2d point = new Vec2d();
        curve.evalInto(0.5, point);                       // the middle: (1.0, 0.5)
        curve.unitTangentInto(0.5, point);                // the driving direction there
        double bend = curve.curvature(0.5);               // 0 here: it changes from left to right
        double length = GaussLegendre.integrateSpeed8(curve, 0.0, 1.0);   // meters
        // doc:end
        assertEquals(0.0, bend, 1.0e-9);
        assertEquals(1.0, Math.hypot(point.x, point.y), 1.0e-9);
        assertTrue(length > Math.hypot(2.0, 1.0) && length < 3.0);
    }

    @Test
    public void theRobotTurnsTowardItsHeading() {
        // doc:begin heading
        HeadingController controller = new HeadingController();
        Pose2d robot = new Pose2d(1.0, 1.0, 0.0);
        double turnSpeed = controller.computeOmega(
                HeadingController.HeadingMode.TARGET_LOCK, robot,
                0.0,                     // how fast the robot turns now
                new Vec2d(1, 0), 0.0,    // path direction and bend
                0.0, new Vec2d(),        // wanted speed, as a number and as a direction
                0.0, 1.0,                // part of the path that is done, length of the path
                0.0, 0.0,                // headings, not used in this mode
                new Vec2d(1.0, 3.0),     // look at this point
                PathConstraints.DEFAULT);
        // The point is to the left, so turnSpeed is positive.
        // doc:end
        assertTrue(turnSpeed > 0.0);
        assertEquals(Math.PI / 2, controller.getLastTargetHeadingRad(), 1.0e-9);
    }

    private static CachedMotor noMotor() {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
    }

    @Test
    public void everyKindOfDriveIsOneLine() {
        CachedMotor frontLeft = noMotor();
        CachedMotor frontRight = noMotor();
        CachedMotor backLeft = noMotor();
        CachedMotor backRight = noMotor();
        CachedMotor left = noMotor();
        CachedMotor right = noMotor();
        CachedMotor center = noMotor();
        // doc:begin drivekinds
        // Subsystem number, then the top speeds you measured: forward, sideways (m/s), turning (rad/s).
        Drive mecanum = HolonomicDrive.mecanum(1, 1.7, 1.4, 4.8,
                frontLeft, frontRight, backLeft, backRight);

        Drive xDrive = HolonomicDrive.xDrive(1, 1.9, 1.9, 5.5,
                frontLeft, frontRight, backLeft, backRight);

        // The middle wheel sits 6 cm behind the point the robot turns around.
        Drive hDrive = HolonomicDrive.hDrive(1, 1.7, 1.5, 6.0, -0.06,
                left, right, center);
        // doc:end
        for (Drive drive : new Drive[] {mecanum, xDrive, hDrive}) {
            drive.setSpeeds(ChassisSpeeds.of(0.85, 0.0, 0.0));
            drive.compute(0.02);
            drive.writeActuators();
        }
        assertEquals(0.85 / 1.9, frontLeft.getLastAppliedPower(), 1.0e-9);
        assertEquals(0.5, right.getLastAppliedPower(), 1.0e-9);
        assertEquals(0.0, center.getLastAppliedPower(), 0.0);
    }

    @Test
    public void theEncodersHelpInOneLine() {
        CachedMotor frontLeft = noMotor();
        CachedMotor frontRight = noMotor();
        CachedMotor backLeft = noMotor();
        CachedMotor backRight = noMotor();
        // doc:begin wheelspeeds
        HolonomicDrive drive = HolonomicDrive.mecanum(1, 1.7, 1.4, 4.8,
                frontLeft, frontRight, backLeft, backRight);

        // Gain, then the encoder ticks per second at the top speed you measured.
        drive.correctWheelSpeeds(0.3, 2500.0);
        // doc:end
        drive.setSpeeds(ChassisSpeeds.of(0.85, 0.0, 0.0));
        drive.readSensors(0.02);
        drive.compute(0.02);
        drive.writeActuators();
        assertEquals(0.5, backRight.getLastAppliedPower(), 1.0e-9);
    }

    // doc:begin swerve
    static SwerveDrive createSwerve(HardwareMap map, PowerBudgeter battery) {
        // 14 cm in front of the middle and 14 cm to the left, then the forward angle you measured.
        return new SwerveDrive(1, 1.6,
                wheel(map, battery, "frontLeft", 0.14, 0.14, 1.93),
                wheel(map, battery, "frontRight", 0.14, -0.14, -0.41),
                wheel(map, battery, "backLeft", -0.14, 0.14, 2.75),
                wheel(map, battery, "backRight", -0.14, -0.14, 0.08));
    }

    static SwerveModule wheel(HardwareMap map, PowerBudgeter battery, String name,
            double forwardMeters, double leftMeters, double forwardAngleRad) {
        DcMotorEx motor = map.get(DcMotorEx.class, name);
        motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        ServoSteering steering = new ServoSteering(
                map.get(CRServo.class, name + "Servo"),
                map.get(AnalogInput.class, name + "Sensor"),
                false, forwardAngleRad);
        return new SwerveModule(forwardMeters, leftMeters,
                new CachedMotor(motor, PowerBudgeter.PriorityTier.DRIVETRAIN, battery),
                steering, 0.5, 0.0);
    }
    // doc:end

    // doc:begin steeringmotor
    static final class MotorSteering implements SwerveSteering {
        private final DcMotorEx motor;
        private final double ticksPerTurn;   // for one whole turn of the wheel

        MotorSteering(DcMotorEx motor, double ticksPerTurn) {
            this.motor = motor;
            this.ticksPerTurn = ticksPerTurn;
            motor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);   // now it points forward
            motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        @Override
        public double readAngleRad() {
            return 2.0 * Math.PI * motor.getCurrentPosition() / ticksPerTurn;
        }

        @Override
        public void setPower(double power) {
            motor.setPower(power);
        }
    }
    // doc:end

    @Test
    public void aSwerveDriveIsCreatedAndDrives() {
        double[] powers = new double[1];
        DcMotorEx motor = (DcMotorEx) Proxy.newProxyInstance(DcMotorEx.class.getClassLoader(),
                new Class<?>[] {DcMotorEx.class}, (proxy, method, args) -> {
                    if (method.getName().equals("setPower")) {
                        powers[0] = (Double) args[0];
                    }
                    return method.getName().equals("getCurrentPosition") ? (Object) 250 : null;
                });
        MotorSteering steering = new MotorSteering(motor, 1000.0);
        assertEquals(Math.PI / 2, steering.readAngleRad(), 1.0e-12);

        CachedMotor front = noMotor();
        CachedMotor back = noMotor();
        SwerveDrive drive = new SwerveDrive(1, 1.6,
                new SwerveModule(0.14, 0.0, front, steering, 0.5, 0.0),
                new SwerveModule(-0.14, 0.0, back, new MotorSteering(motor, 1000.0), 0.5, 0.0));
        drive.setSpeeds(ChassisSpeeds.of(0.0, 0.8, 0.0));
        drive.readSensors(0.02);
        drive.compute(0.02);
        drive.writeActuators();
        assertEquals(0.5, front.getLastAppliedPower(), 1.0e-9);
        assertEquals(0.0, powers[0], 0.0);
        drive.stop();
        assertEquals(0.0, back.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aSmallMovementIsAdded() {
        // doc:begin twist
        Pose2d before = new Pose2d(1.0, 1.0, 0.0);
        Pose2d after = new Pose2d();
        // The robot drove 0.10 m along its own forward direction and turned 0.2 rad meanwhile.
        Twist2d.of(0.10, 0.0, 0.2).expInto(before, after);
        // after is about (1.099, 1.010, 0.2): it also moved a little to the left.
        // doc:end
        assertEquals(1.0993, after.x, 1.0e-4);
        assertEquals(1.0100, after.y, 1.0e-4);
        assertEquals(0.2, after.heading, 1.0e-12);
    }

    @Test
    public void aLineFitsMeasurements() {
        // doc:begin linefit
        double[] power = {0.2, 0.4, 0.6, 0.8};
        double[] speed = {0.3, 0.7, 1.1, 1.5};           // m/s, measured
        double[] line = new double[3];
        MathUtil.olsLinearInto(power, speed, power.length, line);
        // speed = line[0] * power + line[1]. line[2] says how well it fits: 1 is perfect.
        // Here: speed = 2.0 * power - 0.1
        // doc:end
        assertEquals(2.0, line[0], 1.0e-9);
        assertEquals(-0.1, line[1], 1.0e-9);
        assertEquals(1.0, line[2], 1.0e-9);
    }

    @Test
    public void theReadyLiftAndArmAreCreated() {
        int[] ticks = {0};
        Map<String, Double> power = new HashMap<>();
        HardwareMap hardwareMap = new HardwareMap(null, null) {
            @Override
            public <T> T get(Class<? extends T> type, String name) {
                return type.cast(Proxy.newProxyInstance(DcMotorEx.class.getClassLoader(),
                        new Class<?>[] {DcMotorEx.class}, (proxy, method, args) -> {
                            if (method.getName().equals("setPower")) {
                                power.put(name, (Double) args[0]);
                            }
                            return method.getName().equals("getCurrentPosition") ? (Object) ticks[0] : null;
                        }));
            }
        };
                KodiScheduler scheduler = new KodiScheduler();
PowerRobot robot = new PowerRobot();
        Gamepad gamepad2 = new Gamepad();
        Gripper gripper = new Gripper();
        // doc:begin readylift
        DcMotorEx liftMotor = hardwareMap.get(DcMotorEx.class, "lift");
        CachedMotor motor = new CachedMotor(
                liftMotor, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, robot.power);
        motor.configure(DcMotorSimple.Direction.FORWARD,
                DcMotor.RunMode.RUN_WITHOUT_ENCODER, DcMotor.ZeroPowerBehavior.BRAKE);

        Lift lift = new Lift(
                3,                                   // its own subsystem number
                liftMotor::getCurrentPosition,
                4000,                                // encoder ticks for one meter
                0.60,                                // highest target in meters
                0.12,                                // power that carries the weight
                new PidController(8.0, 0.0, 0.50, 0.0),
                motor);                              // or motor1, motor2
        scheduler.registerSubsystem(lift);           // in an OpMode: getScheduler()
        // doc:end

        // doc:begin readybuttons
        Trigger up = scheduler.registerTrigger(new Trigger(() -> gamepad2.y))
                .onTrue(lift.moveTo(0.45, 2.0));     // 45 cm, at most 2 s
        Trigger down = scheduler.registerTrigger(new Trigger(() -> gamepad2.a))
                .onTrue(lift.moveTo(0.0, 2.0));
        // doc:end

        CachedMotor armMotor = noMotor();
        IntSupplier armEncoder = () -> 0;
        // doc:begin readyarm
        Arm arm = new Arm(
                4,                                   // its own subsystem number
                armEncoder,
                500,                                 // encoder ticks for one radian
                Math.toRadians(-40.0),               // lies on its stop here, 0 is level
                Math.toRadians(100.0),               // highest target
                0.20,                                // power that carries it when it is level
                new PidController(1.5, 0.0, 0.10, 0.0),
                armMotor);
        arm.goTo(Math.toRadians(80.0));
        // doc:end

        // doc:begin readyauto
        Command score = Commands.sequence(
                lift.moveTo(0.45, 2.0),
                Commands.runOnce(() -> {
                    if (lift.isThere()) {
                        gripper.open();
                    }
                }));
        // doc:end

        scheduler.tick(0.02);
        assertEquals("nothing moves by itself", 0.0, power.getOrDefault("lift", 0.0), 0.0);
        gamepad2.y = true;
        scheduler.tick(0.02);
        assertEquals(1.0, power.get("lift"), 1.0e-9);
        ticks[0] = 1800;
        scheduler.tick(0.02);
        scheduler.tick(0.02);
        assertTrue(lift.isThere());
        gamepad2.y = false;
        gamepad2.a = true;
        scheduler.tick(0.02);
        scheduler.tick(0.02);
        assertEquals(0.0, lift.getTarget(), 0.0);
        assertTrue(power.get("lift") < 0.0);
        assertTrue(down.getPreviousState() && !up.getPreviousState());
        gamepad2.a = false;
        ticks[0] = 1800;
        scheduler.schedule(score);
        for (int i = 0; i < 4; i++) {
            scheduler.tick(0.02);
        }
        assertEquals(1, gripper.opened);
        arm.readSensors(0.02);
        arm.compute(0.02);
        arm.writeActuators();
        assertEquals(0.7, armMotor.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aPidTurnsAValueIntoPower() {
        double headingWanted = 1.0;
        double headingNow = 0.8;
        double dtSeconds = 0.02;
        // doc:begin readypid
        // Once, in onInit:
        PidController pid = new PidController(2.0, 0.0, 0.10, 0.0);

        // In every loop:
        double power = pid.calculate(headingWanted, headingNow, dtSeconds);
        // doc:end
        assertEquals(0.4, power, 1.0e-12);
    }

    // doc:begin faketeleop
    @TeleOp(name = "Lift")
    public static class LiftTeleOp extends KodiOpMode {
        private Lift lift;

        @Override
        protected void onInit() {
            DcMotorEx device = hardwareMap.get(DcMotorEx.class, "lift");
            CachedMotor motor = new CachedMotor(device, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, null);
            motor.configure(DcMotorSimple.Direction.FORWARD,
                    DcMotor.RunMode.RUN_WITHOUT_ENCODER, DcMotor.ZeroPowerBehavior.BRAKE);
            lift = new Lift(3, device::getCurrentPosition, 4000, 0.60, 0.12,
                    new PidController(8.0, 0.0, 0.50, 0.0), motor);
            getScheduler().registerSubsystem(lift);
            getScheduler().registerTrigger(new Trigger(() -> gamepad2.y)).onTrue(lift.moveTo(0.45, 2.0));
        }

        @Override
        protected void onStop() {
            lift.stop();
        }
    }
    // doc:end

    // doc:begin fakeopmode
    public static class LiftTeleOpTest {
        private final FakeRobot robot = new FakeRobot();
        private final FakeMotor motor = robot.addMotor("lift", 4000) // name, ticks per second at full power
                .setStops(0, 2500)                                   // the bottom and the top, in ticks
                .setWeight(0.12);                                    // power that carries the weight
        private final LiftTeleOp opMode = new LiftTeleOp();

        @Before
        public void pressInitAndStart() {
            opMode.hardwareMap = robot.hardwareMap();
            opMode.gamepad1 = new Gamepad();
            opMode.gamepad2 = new Gamepad();
            opMode.initialize();
            opMode.startMatch();
        }

        @Test
        public void yLiftsIt() {
            opMode.gamepad2.y = true;
            robot.run(2.0, opMode::tickLoop);          // two seconds of the match
            assertEquals(1800, motor.getTicks(), 50);  // 0.45 m
        }
    }
    // doc:end

    public static class LiftFaultTest extends LiftTeleOpTest {
        private final FakeRobot robot = super.robot;
        private final FakeMotor motor = super.motor;
        private final LiftTeleOp opMode = super.opMode;

        // doc:begin fakefault
        @Test
        public void aLooseEncoderSwitchesTheMotorOff() {
            motor.setEncoderLoose(true);
            opMode.gamepad2.y = true;
            robot.run(1.0, opMode::tickLoop);
            assertEquals(0.0, motor.getPower(), 0.0);
        }
        // doc:end

        @Test
        public void somethingInTheWayToo() {
            motor.setBlockedAbove(700);
            opMode.gamepad2.y = true;
            robot.run(1.5, opMode::tickLoop);
            assertEquals(0.0, motor.getPower(), 0.0);
        }
    }

    @Test
    public void theFakeSensorAndServoExamplesWork() {
        // doc:begin fakesensor
        FakeRobot robot = new FakeRobot();
        FakeServo claw = robot.addServo("claw", 0.6);                       // 0.6 s from 0 to 1
        FakeDistanceSensor front = robot.addDistanceSensor("front", 2.0);   // sees up to 2 m

        front.setMeters(0.08);          // now something is 8 cm away

        Servo servo = robot.hardwareMap().get(Servo.class, "claw");
        DistanceSensor sensor = robot.hardwareMap().get(DistanceSensor.class, "front");
        robot.run(1.0, dt -> servo.setPosition(sensor.getDistance(DistanceUnit.CM) < 10 ? 1.0 : 0.0));
        assertEquals(1.0, claw.getPosition(), 0.01);                        // it really is closed
        // doc:end
    }

    private static final class PowerRobot {
        final PowerBudgeter power = new PowerBudgeter(false);
    }

    private static final class Gripper {
        int opened;

        void open() {
            opened++;
        }
    }
}
