package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.ballistics.ShotSolution;
import org.kodikas.ftclib.ballistics.SotmSolver;
import org.kodikas.ftclib.calibration.OdometryScaleAndSkewSolver;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiOpMode;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.localization.VisionMeasurement;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.KodiPathSegment;
import org.kodikas.ftclib.pursuit.PursuitFollower;

/** The library faults of the bug hunt of January 2027. */
public class BugHuntEightTest {

    private static final double DT = 0.02;

    @Test
    public void aCommandThatStartsItsFollowerInIsFinishedDoesNotEndIt() {
        KodiScheduler scheduler = new KodiScheduler();
        List<String> log = new ArrayList<>();
        Command second = new Command() {
            @Override
            public void end(boolean interrupted) {
                log.add("second ended");
            }

            @Override
            public boolean isFinished() {
                return false;
            }

            @Override
            public int requirementsMask() {
                return 1;
            }
        };
        Command first = new Command() {
            @Override
            public boolean isFinished() {
                scheduler.schedule(second);
                return true;
            }

            @Override
            public int requirementsMask() {
                return 1;
            }
        };
        scheduler.schedule(first);
        scheduler.tick(DT);
        scheduler.tick(DT);
        assertTrue(scheduler.isScheduled(second));
        assertEquals(new ArrayList<String>(), log);
    }

    @Test
    public void theTightLoopStopsTheRobotAfterAnError() {
        IllegalStateException broken = new IllegalStateException("loop");
        List<String> log = new ArrayList<>();
        KodiOpMode mode = new KodiOpMode() {
            @Override
            protected void onInit() {
            }

            @Override
            protected void onLoop(double dtSeconds) {
                throw broken;
            }

            @Override
            protected void onStop() {
                log.add("stop");
            }
        };
        assertSame(broken, assertThrows(IllegalStateException.class,
                () -> mode.runTightLoop(() -> true, () -> false)));
        assertEquals(Arrays.asList("stop"), log);
    }

    @Test
    public void aBrokenSpeedAfterAGapDoesNotProveAJump() {
        PoseEstimator estimator = new PoseEstimator();
        estimator.resetPose(1.0, 1.0, 0.0);
        estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.01);
        assertFalse(estimator.updateOdometry(5.0, 1.0, 0.0, 100.0, 0.0, 0.0, 0.06));
        assertEquals(1.0, estimator.getEstimatedPose().x, 1.0e-9);
    }

    @Test
    public void aBrokenTurnSpeedAfterAGapDoesNotProveATurn() {
        for (double brokenTurnSpeed : new double[] {6.5, 20.0, 100.0}) {
            PoseEstimator estimator = new PoseEstimator();
            estimator.resetPose(1.0, 1.0, 0.0);
            estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.01);
            assertFalse(estimator.updateOdometry(1.0, 1.0, 1.2, 0.0, 0.0, brokenTurnSpeed, 0.1));
            assertEquals(0.0, estimator.getEstimatedPose().heading, 1.0e-9);
        }
    }

    @Test
    public void aBrokenTurnSpeedDoesNotProveATurnInTheNextReading() {
        for (double turned : new double[] {0.0, 0.5}) {
            PoseEstimator estimator = new PoseEstimator();
            estimator.resetPose(1.0, 1.0, 0.0);
            estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.01);
            assertTrue(estimator.updateOdometry(1.0, 1.0, turned, 0.0, 0.0, 20.0, 0.1));
            assertFalse(estimator.updateOdometry(1.0, 1.0, turned + 1.2, 0.0, 0.0, 0.0, 0.1));
        }
    }

    @Test
    public void aSlowLoopAfterAResetInATurnLosesNoHeading() {
        for (double gapSec : new double[] {0.02, 0.06, 0.08, 0.15}) {
            PoseEstimator estimator = new PoseEstimator();
            estimator.resetPose(1.0, 1.0, 0.0);
            assertTrue(estimator.updateOdometry(1.0, 1.0, 10.0 * gapSec, 0.0, 0.0, 10.0, gapSec));
            assertTrue(estimator.updateOdometry(1.0, 1.0, 10.0 * gapSec + 0.8, 0.0, 0.0, 10.0, 0.08));
            assertEquals(MathUtil.wrapAngleRad(10.0 * gapSec + 0.8),
                    estimator.getEstimatedPose().heading, 1.0e-6);
        }
    }

    @Test
    public void aHardRealTurnInSlowLoopsIsBelieved() {
        PoseEstimator estimator = new PoseEstimator();
        estimator.resetPose(1.0, 1.0, 0.0);
        estimator.updateOdometry(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.01);
        assertTrue(estimator.updateOdometry(1.0, 1.0, 0.25, 0.0, 0.0, 5.0, 0.1));
        assertTrue(estimator.updateOdometry(1.0, 1.0, 1.0, 0.0, 0.0, 10.0, 0.1));
    }

    @Test
    public void aFastTurnDuringAGapIsBelieved() {
        PoseEstimator estimator = new PoseEstimator();
        estimator.resetPose(1.0, 1.0, 0.0);
        double heading = 0.0;
        for (int i = 0; i < 20; i++) {
            heading += 5.0 * 0.01;
            assertTrue(estimator.updateOdometry(1.0, 1.0, heading, 0.0, 0.0, 5.0, 0.01));
        }
        heading += 5.0 * 0.45;
        estimator.addMissedTime(0.45);
        assertTrue(estimator.updateOdometry(1.0, 1.0, heading, 0.0, 0.0, 5.0, 0.0));
        assertEquals(MathUtil.wrapAngleRad(heading), estimator.getEstimatedPose().heading, 1.0e-6);
    }

    @Test
    public void aPictureFromAGapIsComparedWithTheRightPlace() {
        PoseEstimator estimator = new PoseEstimator();
        estimator.resetPose(0.0, 0.0, 0.0);
        double x = 0.0;
        for (int i = 0; i < 20; i++) {
            x += 0.015;
            assertTrue(estimator.updateOdometry(x, 0.0, 0.0, 1.5, 0.0, 0.0, 0.01));
        }
        x += 0.225;
        estimator.addMissedTime(0.15);
        assertTrue(estimator.updateOdometry(x, 0.0, 0.0, 1.5, 0.0, 0.0, 0.0));
        VisionMeasurement seen = new VisionMeasurement();
        seen.set(x - 0.075, 0.0, 0.0, 0.05, 2.0, 1.0, 1, 2, true);
        estimator.fuseVision(seen, 0.0, 1.0);
        assertEquals(x, estimator.getEstimatedPose().x, 1.0e-3);
    }

    @Test
    public void aShotIsNotReadyWhileTheFlightTimeJumps() {
        BallisticProfile steep = BallisticProfile.createDefault();
        steep.updateTable(new double[] {1.0, 1.2, 1.4, 1.6}, new double[] {0.2, 0.3, 0.4, 0.5},
                new double[] {0.1, 0.9, 0.1, 0.9}, new double[] {0.6, 0.6, 0.6, 0.6});
        ShotSolution shot = new ShotSolution();
        boolean everUnready = false;
        for (double distance = 1.0; distance < 1.7; distance += 0.02) {
            SotmSolver solver = new SotmSolver(steep);
            for (int i = 0; i < 40; i++) {
                solver.solve(new Pose2d(), new ChassisSpeeds(0.6, 0.0, 0.0),
                        new Vec2d(distance, 0.0), 3, false, false, true, shot);
            }
            everUnready |= !shot.isReadyToFire;
        }
        assertTrue(everUnready);
    }

    @Test
    public void aCorrectedPushAlsoCorrectsTheRunsBeforeIt() {
        double counts = 2400.0 * 19.894;
        OdometryScaleAndSkewSolver solver = new OdometryScaleAndSkewSolver();
        assertTrue(solver.recordForwardAxisPush(-4400.0, 0.0));
        assertTrue(solver.recordStrafeAxisPush(0.0, 4400.0));
        for (double way : new double[] {1.0, -1.0}) {
            assertTrue(solver.recordForwardWallRun(
                    way * 2400.0, way * counts, -way * 0.01 * counts, 0.0, 0.0));
            assertTrue(solver.recordStrafeWallRun(
                    way * 2400.0, way * 0.01 * counts, way * counts, 0.0, 0.0));
        }
        assertTrue(solver.recordForwardAxisPush(4400.0, 0.0));
        OdometryScaleAndSkewSolver.ScaleAndSkewResult result = solver.solve();
        assertTrue(result.passed);
        assertEquals(0.01, result.strSkewRad, 1.0e-4);
        assertEquals(0.01, result.fwdSkewRad, 1.0e-4);
    }

    @Test
    public void anEventThatCancelsThePathStopsTheEventsAfterIt() {
        PursuitFollower follower = new PursuitFollower();
        List<String> log = new ArrayList<>();
        KodiPathChain chain = KodiPathChain.builder(new Pose2d())
                .lineTo(new Vec2d(1.0, 0.0)).withConstantHeading(0.0)
                .onProgress(0.0, Commands.runOnce(() -> {
                    log.add("first");
                    follower.cancel();
                }))
                .onProgress(0.0, Commands.runOnce(() -> log.add("second")))
                .onDistanceRemaining(2.0, Commands.runOnce(() -> log.add("third")))
                .build();
        follower.start(chain);
        KodiScheduler scheduler = new KodiScheduler();
        ChassisSpeeds out = new ChassisSpeeds();
        follower.update(new Pose2d(), null, DT, scheduler, out);
        scheduler.tick(DT);
        assertEquals(Arrays.asList("first"), log);
        assertEquals(0.0, Math.abs(out.vx) + Math.abs(out.vy) + Math.abs(out.omega), 0.0);
    }

    @Test
    public void aRobotBesideTheEndStillReachesIt() {
        for (double aside : new double[] {-0.30, -0.12, 0.12, 0.30}) {
            PursuitFollower follower = new PursuitFollower();
            follower.start(KodiPathChain.builder(new Pose2d())
                    .lineTo(new Vec2d(1.0, 0.0)).withConstantHeading(0.0).build());
            Pose2d pose = new Pose2d(1.0, aside, 0.0);
            ChassisSpeeds out = new ChassisSpeeds();
            for (int i = 0; i < 300 && !follower.isFinished(); i++) {
                follower.update(pose, null, DT, out);
                pose.x += out.vx * DT;
                pose.y += out.vy * DT;
                pose.heading += out.omega * DT;
            }
            assertTrue("aside " + aside + " ends at " + pose.x + " " + pose.y, follower.isFinished());
            assertEquals(0.0, Math.hypot(pose.x - 1.0, pose.y), 0.05);
        }
    }

    @Test
    public void aHalfTurnGoesTheSameWayRoundForBothAlliances() {
        for (double from : new double[] {0.0, 0.3, Math.PI / 2.0, -1.0, Math.PI}) {
            for (double way : new double[] {Math.PI, -Math.PI}) {
                KodiPathChain red = KodiPathChain.builder(new Pose2d(0.5, 0.5, from))
                        .lineTo(new Vec2d(1.5, 0.5)).withLinearHeading(from, from + way).build();
                KodiPathChain blue = red.mirrorForAlliance(KodiPathChain.Alliance.BLUE,
                        KodiPathChain.FieldSymmetry.ROTATIONAL_180, 3.6);
                KodiPathSegment a = red.getSegment(0);
                KodiPathSegment b = blue.getSegment(0);
                double redTurn = MathUtil.angleDiffRad(a.endHeadingRad, a.startHeadingRad);
                double blueTurn = MathUtil.angleDiffRad(b.endHeadingRad, b.startHeadingRad);
                assertTrue(from + " " + redTurn + " " + blueTurn, redTurn * blueTurn > 0.0);
            }
        }
    }
}
