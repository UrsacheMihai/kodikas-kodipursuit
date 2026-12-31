package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.Servo;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.ballistics.ShotSolution;
import org.kodikas.ftclib.ballistics.SotmSolver;
import org.kodikas.ftclib.calibration.CameraExtrinsicSolver;
import org.kodikas.ftclib.calibration.DeadWheelSpinCalibrator;
import org.kodikas.ftclib.calibration.DynamicSotmCalibrator;
import org.kodikas.ftclib.calibration.KinematicArcCameraSolver;
import org.kodikas.ftclib.calibration.OdometryScaleAndSkewSolver;
import org.kodikas.ftclib.calibration.TurretAimCalibrator;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiOpMode;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.hardware.CachedServo;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.hardware.TelemetryCompact;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.localization.VisionMeasurement;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.PursuitFollower;

/** The smaller library faults of the bug hunt of December 2026. */
public class BugHuntSevenTest {

    private static final double DT = 0.02;

    /** Writes down what happens to it. */
    private static class Noted implements Command {
        final List<String> log = new ArrayList<>();
        final int mask;
        Runnable inLoop = () -> { };
        boolean finished;

        Noted(int mask) {
            this.mask = mask;
        }

        @Override
        public void init() {
            log.add("init");
        }

        @Override
        public void execute(double dtSeconds) {
            log.add("loop");
            inLoop.run();
        }

        @Override
        public boolean isFinished() {
            return finished;
        }

        @Override
        public void end(boolean interrupted) {
            log.add(interrupted ? "stopped" : "done");
        }

        @Override
        public int requirementsMask() {
            return mask;
        }
    }

    @Test
    public void aChildThatEndsItsOwnGroupStopsItCleanly() {
        for (int kind = 0; kind < 3; kind++) {
            KodiScheduler scheduler = new KodiScheduler();
            Noted first = new Noted(1);
            Noted second = new Noted(2);
            Noted other = new Noted(1);
            first.finished = true;
            Command group = kind == 0 ? Commands.sequence(first, second)
                    : kind == 1 ? Commands.parallel(first, second) : Commands.race(first, second);
            first.inLoop = () -> scheduler.schedule(other);
            scheduler.schedule(group);
            scheduler.tick(DT);
            scheduler.tick(DT);
            assertEquals("group " + kind, Arrays.asList("init", "loop", "stopped"), first.log);
            assertEquals("group " + kind,
                    kind == 0 ? new ArrayList<String>() : Arrays.asList("init", "stopped"), second.log);
            assertTrue(scheduler.isScheduled(other));
        }
    }

    @Test
    public void groupsStillRunToTheirEndAndCanBeUsedAgain() {
        Noted a = new Noted(1);
        Noted b = new Noted(2);
        a.finished = true;
        b.finished = true;
        Command sequence = Commands.sequence(null, a, null, b);
        KodiScheduler scheduler = new KodiScheduler();
        for (int round = 0; round < 2; round++) {
            a.log.clear();
            b.log.clear();
            scheduler.schedule(sequence);
            for (int i = 0; i < 4; i++) {
                scheduler.tick(DT);
            }
            assertFalse(scheduler.isScheduled(sequence));
            assertEquals(Arrays.asList("init", "loop", "done"), a.log);
            assertEquals(Arrays.asList("init", "loop", "done"), b.log);
        }
    }

    @Test
    public void aGroupStartedAgainWhileItEndsRunsAsANewGroup() {
        for (int kind = 0; kind < 2; kind++) {
            KodiScheduler scheduler = new KodiScheduler();
            Command[] group = new Command[1];
            boolean[] again = {true};
            Noted first = new Noted(1) {
                @Override
                public void end(boolean interrupted) {
                    super.end(interrupted);
                    if (again[0]) {
                        again[0] = false;
                        scheduler.schedule(group[0]);
                    }
                }
            };
            Noted second = new Noted(2);
            group[0] = kind == 0 ? Commands.race(first, second) : Commands.parallel(first, second);
            scheduler.schedule(group[0]);
            scheduler.tick(DT);
            if (kind == 0) {
                first.finished = true;
                scheduler.tick(DT);
                first.finished = false;
            } else {
                scheduler.cancel(group[0]);
            }
            assertTrue(scheduler.isScheduled(group[0]));
            assertEquals("init", first.log.get(first.log.size() - 1));
            assertEquals("the old run ends before the new one starts",
                    Arrays.asList("stopped", "init"),
                    second.log.subList(second.log.size() - 2, second.log.size()));
            scheduler.tick(DT);
            assertEquals("loop", second.log.get(second.log.size() - 1));
            scheduler.cancel(group[0]);
            assertEquals("stopped", first.log.get(first.log.size() - 1));
            assertEquals("stopped", second.log.get(second.log.size() - 1));
        }
    }

    @Test
    public void aGroupStoppedWhileItEndsStaysStopped() {
        KodiScheduler scheduler = new KodiScheduler();
        Command[] group = new Command[1];
        Noted first = new Noted(1) {
            @Override
            public void end(boolean interrupted) {
                super.end(interrupted);
                scheduler.schedule(group[0]);
            }
        };
        Noted second = new Noted(2) {
            @Override
            public void end(boolean interrupted) {
                super.end(interrupted);
                scheduler.cancel(group[0]);
            }
        };
        group[0] = Commands.race(first, second);
        scheduler.schedule(group[0]);
        scheduler.tick(DT);
        scheduler.cancel(group[0]);
        assertFalse(scheduler.isScheduled(group[0]));
        assertTrue(group[0].isFinished());
        assertEquals(Arrays.asList("init", "loop", "stopped"), first.log);
        assertEquals(Arrays.asList("init", "loop", "stopped"), second.log);
    }

    @Test
    public void settingsThatAreNotNumbersChangeNothing() {
        double[] wrong = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : wrong) {
            PoseEstimator estimator = new PoseEstimator();
            estimator.resetPose(1.0, 2.0, 0.5);
            estimator.resetPose(bad, 0.0, 0.0);
            estimator.resetPose(new Pose2d(0.0, bad, 0.0), new Pose2d());
            estimator.resetPose(new Pose2d(), new Pose2d(0.0, 0.0, bad));
            assertEquals(1.0, estimator.getEstimatedPose().x, 0.0);
            assertEquals(2.0, estimator.getEstimatedPose().y, 0.0);
            assertEquals(0.5, estimator.getEstimatedPose().heading, 1.0e-12);

            CachedServo servo = new CachedServo(null, 0.2, 0.8, false);
            servo.setEndpointLimits(bad, 0.9);
            servo.setEndpointLimits(0.1, bad);
            servo.setTargetPosition(0.0);
            assertEquals(0.2, servo.getLastClampedPosition(), 0.0);
            servo = new CachedServo(null, bad, 0.95, false);
            servo.setTargetPosition(0.7);
            assertEquals(0.7, servo.getLastClampedPosition(), 0.0);

            double step = estimator.getMaxStepMetersPerTick();
            double turn = estimator.getMaxHeadingStepRadPerTick();
            estimator.setMaxStepMetersPerTick(bad);
            estimator.setMaxHeadingStepRadPerTick(bad);
            assertEquals(step, estimator.getMaxStepMetersPerTick(), 0.0);
            assertEquals(turn, estimator.getMaxHeadingStepRadPerTick(), 0.0);
        }
        assertThrows(IllegalArgumentException.class,
                () -> new SotmSolver(BallisticProfile.createDefault(), Double.NaN, 0.0));
    }

    @Test
    public void cameraSettingsThatAreNotNumbersDoNotMoveTheRobot() {
        for (int which = 0; which < 6; which++) {
            PoseEstimator estimator = new PoseEstimator();
            estimator.resetPose(1.0, 1.0, 0.0);
            double[] v = {0.5, 0.05, 0.45, 0.12, 115.0};
            estimator.setVisionParameters(v[0], v[1], v[2], v[3], v[4]);
            if (which < 5) {
                v[which] = Double.NaN;
                estimator.setVisionParameters(v[0], v[1], v[2], v[3], v[4]);
            } else {
                estimator.setApplyCameraToTurretParallax(true);
                estimator.setParallaxOffsets(Double.NaN, 0.0, 0.0, 0.0);
            }
            VisionMeasurement picture = new VisionMeasurement();
            picture.set(1.04, 1.0, 0.0, 0.0, 5.0, 1.0, 12, true);
            for (int i = 0; i < 100; i++) {
                estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, DT);
                estimator.fuseVision(picture, 0.0, 10.0);
            }
            assertTrue(Double.isFinite(estimator.getEstimatedPose().x));
            assertTrue(estimator.getEstimatedPose().x > 1.0);
        }
    }

    @Test
    public void childrenThatRunTogetherMayNotShareASubsystem() {
        assertThrows(IllegalArgumentException.class, () -> Commands.parallel(new Noted(1), new Noted(3)));
        assertThrows(IllegalArgumentException.class, () -> Commands.race(new Noted(4), null, new Noted(4)));
        Commands.sequence(new Noted(1), new Noted(1));
        Commands.parallel(new Noted(1), new Noted(2), new Noted(0), new Noted(0));
    }

    @Test
    public void twoSubsystemsCannotHaveTheSameNumber() {
        KodiScheduler scheduler = new KodiScheduler();
        Subsystem arm = () -> 3;
        Subsystem lift = () -> 3;
        scheduler.registerSubsystem(arm);
        scheduler.registerSubsystem(arm);
        assertThrows(IllegalArgumentException.class, () -> scheduler.registerSubsystem(lift));
    }

    @Test
    public void aLoopTimeThatIsNotANumberDoesNotReachTheRobot() {
        List<Double> seen = new ArrayList<>();
        KodiOpMode mode = new KodiOpMode() {
            @Override
            protected void onInit() {
            }

            @Override
            protected void onLoop(double dtSeconds) {
                seen.add(dtSeconds);
            }
        };
        mode.initialize();
        mode.tickLoop(Double.NaN);
        assertTrue(Double.isFinite(seen.get(0)));
    }

    @Test
    public void aLostPlaceStopsTheFollowerForThatLoopOnly() {
        for (int bad = 0; bad < 4; bad++) {
            Pose2d pose = new Pose2d();
            Pose2d cleanPose = new Pose2d();
            PursuitFollower follower = started();
            PursuitFollower clean = started();
            ChassisSpeeds out = new ChassisSpeeds();
            ChassisSpeeds cleanOut = new ChassisSpeeds();
            for (int i = 0; i < 400; i++) {
                if (i == 30) {
                    Pose2d lost = new Pose2d(bad == 0 ? Double.NaN : pose.x, bad == 1 ? Double.NaN : pose.y,
                            bad == 2 ? Double.POSITIVE_INFINITY : pose.heading);
                    follower.update(lost, null, bad == 3 ? Double.NaN : DT, out);
                    if (bad < 3) {
                        assertEquals(0.0, Math.abs(out.vx) + Math.abs(out.vy) + Math.abs(out.omega), 0.0);
                    }
                }
                follower.update(pose, null, DT, out);
                clean.update(cleanPose, null, DT, cleanOut);
                assertTrue("reading " + bad, Double.isFinite(out.vx + out.vy + out.omega));
                move(pose, out);
                move(cleanPose, cleanOut);
            }
            assertTrue("reading " + bad, follower.isFinished());
            assertEquals("reading " + bad, cleanPose.x, pose.x, 0.02);
        }
    }

    private static PursuitFollower started() {
        PursuitFollower follower = new PursuitFollower();
        follower.start(KodiPathChain.builder(new Pose2d())
                .lineTo(new Vec2d(1.5, 0.0)).withConstantHeading(0.0).build());
        return follower;
    }

    private static void move(Pose2d pose, ChassisSpeeds speed) {
        double cos = Math.cos(pose.heading);
        double sin = Math.sin(pose.heading);
        pose.x += (speed.vx * cos - speed.vy * sin) * DT;
        pose.y += (speed.vx * sin + speed.vy * cos) * DT;
        pose.heading += speed.omega * DT;
    }

    @Test
    public void newServoLimitsAlwaysMoveTheServoInside() {
        double[] position = {Double.NaN};
        Servo raw = (Servo) Proxy.newProxyInstance(Servo.class.getClassLoader(), new Class<?>[] {Servo.class},
                (proxy, method, args) -> {
                    if ("setPosition".equals(method.getName())) {
                        position[0] = (Double) args[0];
                    }
                    return null;
                });
        CachedServo servo = new CachedServo(raw);
        servo.setWriteDeadband(0.01);
        servo.setTargetPosition(0.505);
        servo.flush();
        assertEquals(0.505, position[0], 1.0e-9);
        servo.setEndpointLimits(0.1, 0.5);
        servo.flush();
        assertEquals(0.5, position[0], 1.0e-9);

        servo.setEndpointLimits(0.0, 1.0);
        servo.setTargetPosition(0.9);
        servo.beginSoftStart(0.85, 0.5);
        servo.setEndpointLimits(0.1, 0.6);
        servo.flush(1L, 0.001);
        assertTrue("wrote " + position[0], position[0] <= 0.6);
    }

    @Test
    public void theScreenStaysOnTheRealClockInARealOpMode() {
        TelemetryCompact screen = new TelemetryCompact(null);
        screen.useWallClock();
        screen.beginTick(DT);
        assertFalse(screen.isVirtualClockActive());
        screen.advanceClockSeconds(DT);
        assertTrue("a simulation still chooses its own clock", screen.isVirtualClockActive());
        screen.useWallClock();
        assertFalse(screen.isVirtualClockActive());
    }

    @Test
    public void theReportedDriveFactorIsTheOneInUse() {
        PowerBudgeter budgeter = new PowerBudgeter();
        budgeter.setDrivetrainVoltageNormalizationEnabled(true);
        budgeter.update(11.0);
        assertEquals(budgeter.getDrivetrainNormalizedScale(),
                budgeter.getTierScale(PowerBudgeter.PriorityTier.DRIVETRAIN), 0.0);
        assertTrue(budgeter.getTierScale(PowerBudgeter.PriorityTier.DRIVETRAIN) > 1.0);
    }

    @Test
    public void aWrongShotTableIsRefusedAndTheOldOneStays() {
        BallisticProfile profile = BallisticProfile.createDefault();
        double before = profile.evaluateHoodPitch(1.5);
        double[] near = {1.0, 2.0, 3.0};
        double[] good = {0.3, 0.4, 0.5};
        double[] bad = {0.3, Double.NaN, 0.5};
        double[] endless = {1.0, 2.0, Double.POSITIVE_INFINITY};
        assertThrows(IllegalArgumentException.class,
                () -> profile.updateTable(near, new double[] {0.3, 0.4}, good, good));
        assertThrows(IllegalArgumentException.class, () -> profile.updateTable(near, bad, good, good));
        assertThrows(IllegalArgumentException.class, () -> profile.updateTable(near, good, bad, good));
        assertThrows(IllegalArgumentException.class, () -> profile.updateTable(near, good, good, bad));
        assertThrows(IllegalArgumentException.class, () -> profile.updateTable(endless, good, good, good));
        profile.setHoodSafetyClamps(Double.NaN, 0.9);
        profile.setWarmIdlePower(Double.NaN);
        profile.setMaxFlywheelRpm(Double.POSITIVE_INFINITY);
        assertEquals(before, profile.evaluateHoodPitch(1.5), 0.0);
        assertTrue(Double.isFinite(profile.getWarmIdlePower() + profile.getMaxFlywheelRpm()));
    }

    @Test
    public void theShotSolverRefusesSettingsThatAreNotNumbers() {
        SotmSolver solver = new SotmSolver(BallisticProfile.createDefault());
        double nan = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> solver.setTurretPivotOffset(nan, 0.0));
        assertThrows(IllegalArgumentException.class, () -> solver.setGearReduction(nan, 2.75));
        assertThrows(IllegalArgumentException.class, () -> solver.setAngularLimitsDeg(60.0, nan, 70.0));
        assertThrows(IllegalArgumentException.class, () -> solver.setAngularLimitsDeg(-60.0, 55.0, 70.0));
        assertThrows(IllegalArgumentException.class, () -> solver.setSchmittTolerancesDeg(3.0, 2.0));
        assertThrows(IllegalArgumentException.class, () -> solver.setServoPhaseLagSec(nan));
        assertThrows(IllegalArgumentException.class, () -> solver.setHeadingAssistGains(nan, 1.0));
        assertThrows(IllegalArgumentException.class, () -> solver.setCenterPwm(nan));
        assertEquals(60.0, solver.getSoftLimitDeg(), 1.0e-9);
    }

    @Test
    public void theTurretNeverPromisesAnAngleTheServoCannotReach() {
        SotmSolver solver = new SotmSolver(BallisticProfile.createDefault());
        ShotSolution target = new ShotSolution();
        solver.setGearReduction(350.0, 2.75);
        solver.setAngularLimitsDeg(60.0, 55.0, 70.0);
        for (double centre : new double[] {0.40, 0.50, 0.60}) {
            solver.setCenterPwm(centre);
            for (int deg = -58; deg <= 58; deg += 2) {
                double angle = Math.toRadians(deg);
                solver.resetVelocityFilter();
                solver.solve(new Pose2d(), new ChassisSpeeds(),
                        new Vec2d(2.0 * Math.cos(angle), 2.0 * Math.sin(angle)),
                        3, false, false, true, target);
                double reached = solver.servoNormalizedToYawRad(target.turretServoNormalized);
                assertEquals("centre " + centre + " angle " + deg, reached, target.turretYawRad, 1.0e-6);
                boolean cut = Math.abs(reached - angle) > 1.0e-6;
                assertEquals("centre " + centre + " angle " + deg, cut || Math.abs(deg) > 55,
                        Math.abs(target.headingAssistOmegaRadPerSec) > 0.0);
            }
        }
    }

    @Test
    public void aCameraPictureMovesTheRobotsMiddleNotItsTurret() {
        PoseEstimator estimator = new PoseEstimator();
        estimator.setParallaxOffsets(0.15, 0.02, -0.06, 0.01);
        estimator.setApplyCameraToTurretParallax(true);
        double heading = 0.7;
        estimator.resetPose(1.0, 2.0, heading);
        VisionMeasurement picture = new VisionMeasurement();
        double x = 1.0 + 0.15 * Math.cos(heading) - 0.02 * Math.sin(heading);
        double y = 2.0 + 0.15 * Math.sin(heading) + 0.02 * Math.cos(heading);
        picture.set(x, y, heading, 0.0, 5.0, 1.0, 12, true);
        for (int i = 0; i < 100; i++) {
            estimator.updateOdometry(0.0, 0.0, heading, 0.0, 0.0, 0.0, DT);
            estimator.fuseVision(picture, 0.0, 10.0);
        }
        Pose2d pose = new Pose2d();
        estimator.getEstimatedPoseInto(pose);
        assertEquals(1.0, pose.x, 1.0e-6);
        assertEquals(2.0, pose.y, 1.0e-6);
    }

    @Test
    public void wallRunsNeedThePushTestsFirst() {
        double counts = 2400.0 * 19.89;
        OdometryScaleAndSkewSolver solver = new OdometryScaleAndSkewSolver();
        assertFalse(solver.recordForwardWallRun(2400.0, counts, 0.0, 0.0, 0.0));
        assertEquals("PUSH_TEST_MISSING", solver.getResult().faultCode.name());
        assertFalse(solver.recordStrafeWallRun(2400.0, 0.0, counts, 0.0, 0.0));
        assertFalse(solver.solve().passed);
        for (double forwardPod : new double[] {1.0, -1.0}) {
            for (double strafePod : new double[] {1.0, -1.0}) {
                solver.reset();
                assertTrue(solver.recordForwardAxisPush(forwardPod * 4400.0, 0.0));
                assertTrue(solver.recordStrafeAxisPush(0.0, strafePod * 4400.0));
                for (double way : new double[] {1.0, -1.0}) {
                    assertTrue(solver.recordForwardWallRun(way * 2400.0,
                            way * forwardPod * counts, -way * strafePod * 0.01 * counts, 0.0, 0.0));
                    assertTrue(solver.recordStrafeWallRun(way * 2400.0,
                            way * forwardPod * 0.01 * counts, way * strafePod * counts, 0.0, 0.0));
                }
                OdometryScaleAndSkewSolver.ScaleAndSkewResult result = solver.solve();
                assertTrue(result.passed);
                assertEquals(0.01, result.strSkewRad, 1.0e-4);
                assertEquals(0.01, result.fwdSkewRad, 1.0e-4);
            }
        }
    }

    @Test
    public void aTiltedCameraIsPlacedWhereItReallyIs() {
        double[] seen = new double[2];
        for (int round = 0; round < 2; round++) {
            CameraExtrinsicSolver solver = new CameraExtrinsicSolver();
            solver.setReferenceTagPlanePitchRad(round * Math.toRadians(30.0));
            for (int i = 0; i < 3; i++) {
                double pitch = 0.2 + 0.2 * i;
                double up = Math.atan2(0.60, 1.0) - pitch;
                assertTrue(solver.recordPinholeObservation(0.5 + 0.1 * i, 1.2, 0.0, 0.88, 1.0, 0.0, up, pitch));
            }
            seen[round] = solver.solve().datumPitchOffsetRad;
        }
        assertEquals("the pitch is already measured from the floor", seen[0], seen[1], 1.0e-9);
    }

    @Test
    public void theCameraPlaceBelongsToTheTiltTheServoReaches() {
        KinematicArcCameraSolver solver = new KinematicArcCameraSolver();
        double anchor = KinematicArcCameraSolver.DEFAULT_ANCHOR_PWM;
        for (int i = 0; i < 6; i++) {
            double pwm = anchor + 0.04 * i;
            double pitch = 0.2 - 3.0 * (pwm - anchor);
            double camX = 0.10 + 0.022 * Math.cos(pitch) - 0.028 * Math.sin(pitch);
            double camZ = 0.25 + 0.022 * Math.sin(pitch) + 0.028 * Math.cos(pitch);
            double dx = 1.5 - camX;
            double dz = 0.40 - camZ;
            assertTrue(solver.recordCameraSpaceObs(pwm, 1.5, 0.0, 0.40, 0.0,
                    dx * Math.sin(pitch) - dz * Math.cos(pitch), dx * Math.cos(pitch) + dz * Math.sin(pitch),
                    pitch, 0.0, camX));
        }
        KinematicArcCameraSolver.ArcCameraResult result = solver.solve(0.1, -1.2, 0.05, 0.40);
        double reached = result.evaluatePitchRad(result.floorServoPwm, anchor);
        assertEquals(0.40, result.floorServoPwm, 0.0);
        assertEquals(result.evaluateXCamM(reached), result.floorXCamM, 1.0e-9);
        assertEquals(result.evaluateZCamM(reached), result.floorZCamM, 1.0e-9);
        assertEquals(result.evaluateXCamM(0.1), result.aprilTagXCamM, 1.0e-9);
        assertTrue(result.aprilTagPitchReached);
        assertFalse(result.floorPitchReached);
    }

    @Test
    public void podsNextToTheMiddleKeepTheirUnit() {
        for (int round = 0; round < 2; round++) {
            DeadWheelSpinCalibrator calibrator = new DeadWheelSpinCalibrator();
            if (round == 1) {
                calibrator.setMillimeters(true);
            }
            for (int i = 1; i <= 200; i++) {
                double turn = 0.1 * i;
                double noise = 2.0 * Math.sin(17.0 * i);
                assertTrue(calibrator.recordSpinSample(turn, -0.6 * turn + noise, 0.5 * turn - noise));
            }
            assertEquals(round == 1, calibrator.solveSpinRegression().regressionPassed);
        }
    }

    @Test
    public void aFitWithoutASpareSightingDoesNotInventAnOffset() {
        TurretAimCalibrator calibrator = new TurretAimCalibrator();
        calibrator.setSolvePivotOffsetX(true);
        double[] headings = {0.0, 0.45, -0.60, 0.30};
        double[] wrong = {0.0, 0.0, Math.toRadians(1.5), 0.0};
        double span = Math.toRadians(350.0 / 2.75);
        for (int i = 0; i < 4; i++) {
            double yaw = Math.atan2(-1.8 * Math.sin(headings[i]), 1.8 * Math.cos(headings[i]) + 0.055);
            assertTrue(calibrator.recordObservation(headings[i], 0.5 + (yaw + wrong[i]) / span, 1.8));
            if (i == 2) {
                assertEquals(calibrator.getFixedTurretOffsetXMeters(),
                        calibrator.solve().turretOffsetXMeters, 0.0);
            }
        }
        assertTrue("a wrong sighting shows with a spare one", calibrator.solve().rmsErrorRad > 1.0e-4);
    }

    @Test
    public void twoRadialShotsAreNotEnough() {
        DynamicSotmCalibrator calibrator = new DynamicSotmCalibrator();
        for (int shots = 1; shots <= 4; shots++) {
            double sign = shots % 2 == 0 ? -1.0 : 1.0;
            assertTrue(calibrator.recordRadialShot(sign * 0.9, sign * 0.03));
            assertEquals(shots >= 4, calibrator.solveRadialDiagnostic(1.8, 0.19).passed);
        }
    }
}
