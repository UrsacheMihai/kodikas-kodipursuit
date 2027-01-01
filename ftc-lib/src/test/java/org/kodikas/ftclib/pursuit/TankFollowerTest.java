package org.kodikas.ftclib.pursuit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.Locale;
import org.junit.Test;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.drive.TankDrive;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/** Drives a simulated tank robot along paths. The simulated wheels react late and lose speed when turning. */
public class TankFollowerTest {
    private static final double DT = 0.02;
    private static final double TOP = 1.8;
    private static final double HALF_TRACK = 0.19;

    private static final class Robot {
        final Pose2d pose = new Pose2d();
        final ChassisSpeeds moving = new ChassisSpeeds();
        final ChassisSpeeds wish = new ChassisSpeeds();
        final TankFollower follower = new TankFollower();
        final CachedMotor left = motor();
        final CachedMotor right = motor();
        final TankDrive drive = new TankDrive(1, TOP, TOP / HALF_TRACK,
                new CachedMotor[] {left}, new CachedMotor[] {right});
        double lag = 0.13;
        double turnKept = 1.0;
        /** Power a standing robot needs before it moves at all, and how much friction takes away while it moves. */
        double startPower;
        double rubPower;
        boolean speedKnown = true;
        double leftSpeed;
        double rightSpeed;
        double time;
        double farthestBeside;

        Robot(double x, double y, double degrees) {
            pose.set(x, y, Math.toRadians(degrees));
        }

        private static CachedMotor motor() {
            return new CachedMotor(null, PowerBudgeter.PriorityTier.DRIVETRAIN, null, 0.0);
        }

        void step() {
            follower.update(pose, speedKnown ? moving : null, DT, null, wish);
            assertEquals(0.0, wish.vy, 0.0);
            drive.setSpeeds(wish);
            drive.compute(DT);
            drive.writeActuators();
            int parts = 10;
            for (int i = 0; i < parts; i++) {
                double h = DT / parts;
                leftSpeed = wheel(leftSpeed, left.getLastAppliedPower(), h);
                rightSpeed = wheel(rightSpeed, right.getLastAppliedPower(), h);
                double v = 0.5 * (leftSpeed + rightSpeed);
                double w = turnKept * 0.5 * (rightSpeed - leftSpeed) / HALF_TRACK;
                pose.set(pose.x + v * Math.cos(pose.heading) * h, pose.y + v * Math.sin(pose.heading) * h,
                        pose.heading + w * h);
                moving.set(v, 0.0, w);
            }
            time += DT;
        }

        private double wheel(double speed, double power, double h) {
            if (speed == 0.0 && Math.abs(power) < startPower) {
                return 0.0;
            }
            double rub = Math.signum(speed == 0.0 ? power : speed) * rubPower;
            double next = speed + ((power - rub) * TOP - speed) * h / lag;
            return rubPower > 0.0 && next * speed < 0.0 ? 0.0 : next;
        }

        void run(double seconds) {
            double until = time + seconds;
            while (follower.isActive()) {
                step();
                farthestBeside = Math.max(farthestBeside, Math.abs(follower.getLastSignedCrossTrackError()));
                assertTrue("not finished at " + pose + " segment " + follower.getCurrentSegmentIndex(), time < until);
            }
        }

        void isAt(double x, double y, double degrees, double tolerance) {
            String text = String.format(Locale.ROOT, "x %.3f y %.3f heading %.1f after %.2f s, farthest beside %.3f",
                    pose.x, pose.y, Math.toDegrees(pose.heading), time, farthestBeside);
            assertEquals(text, 0.0, Math.hypot(pose.x - x, pose.y - y), tolerance);
            assertEquals(text, 0.0, Math.toDegrees(MathUtil.angleDiffRad(Math.toRadians(degrees), pose.heading)), 3.0);
        }
    }

    private static KodiPathChain curve(double degrees) {
        return KodiPathChain.builder(Pose2d.of(0.3, 0.6, Math.toRadians(degrees)))
                .hermiteQuinticTo(Vec2d.of(1.5, 1.2), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                .build();
    }

    @Test
    public void itStopsAtTheEndOfAStraightLine() {
        Robot robot = new Robot(0.3, 0.6, 0);
        robot.follower.start(KodiPathChain.builder(robot.pose).lineTo(Vec2d.of(1.8, 0.6)).build());
        robot.run(4.0);
        robot.isAt(1.8, 0.6, 0, 0.04);
        assertTrue(robot.follower.isFinished());
        assertTrue(robot.follower.getDistanceToEndM() < 0.04);
    }

    @Test
    public void itStaysOnACurveWithDifferentMotorsAndTires() {
        for (double lag : new double[] {0.02, 0.13, 0.20}) {
            for (double kept : new double[] {1.0, 0.8}) {
                Robot robot = new Robot(0.3, 0.6, 0);
                robot.lag = lag;
                robot.turnKept = kept;
                robot.follower.start(curve(0));
                robot.run(5.0);
                boolean normal = lag <= 0.13 && kept == 1.0;
                robot.isAt(1.5, 1.2, 0, normal ? 0.05 : 0.08);
                assertTrue("beside " + robot.farthestBeside + " lag " + lag + " kept " + kept,
                        robot.farthestBeside < (normal ? 0.06 : 0.08));
            }
        }
    }

    @Test
    public void itDrivesACurveBackwards() {
        Robot robot = new Robot(0.3, 0.6, 180);
        robot.follower.start(KodiPathChain.builder(robot.pose)
                .hermiteQuinticTo(Vec2d.of(1.5, 1.2), Vec2d.of(1.2, 0.0), Vec2d.of(1.2, 0.0))
                .withBackwardsHeading()
                .build());
        robot.step();
        assertTrue(robot.wish.vx < 0.0);
        robot.run(5.0);
        robot.isAt(1.5, 1.2, 180, 0.06);
        assertTrue("beside " + robot.farthestBeside, robot.farthestBeside < 0.08);
    }

    @Test
    public void itFindsThePathWhenItStartsBesideIt() {
        for (double beside : new double[] {-0.25, 0.25}) {
            Robot robot = new Robot(0.3, 0.6 + beside, 0);
            robot.follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(2.7, 0.6)).build());
            robot.run(5.0);
            robot.isAt(2.7, 0.6, 0, 0.04);
        }
    }

    @Test
    public void itTurnsOnTheSpotWhenItLooksTheWrongWay() {
        for (double degrees : new double[] {90, -120, 179}) {
            Robot robot = new Robot(0.3, 0.6, degrees);
            robot.follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.8, 0.6)).build());
            robot.step();
            assertEquals(0.0, robot.wish.vx, 0.0);
            assertEquals(-Math.signum(degrees), Math.signum(robot.wish.omega), 0.0);
            robot.run(5.0);
            robot.isAt(1.8, 0.6, 0, 0.04);
        }
    }

    @Test
    public void aVeryShortPathWaitsForTheTurn() {
        Robot robot = new Robot(0.3, 0.6, 178);
        PathConstraints slowTurn = new PathConstraints();
        slowTurn.maxOmegaRadPerSec = 1.5;
        robot.follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0))
                .lineTo(Vec2d.of(0.44, 0.6)).withConstraints(slowTurn).build());
        robot.run(6.0);
        assertEquals(0.44, robot.pose.x, 0.035);
        robot.isAt(0.44, 0.6, 0, 0.08); // it drifts a little to the side while it still turns
    }

    @Test
    public void itComesBackAfterAPush() {
        Robot robot = new Robot(0.3, 0.6, 0);
        robot.follower.start(KodiPathChain.builder(robot.pose).lineTo(Vec2d.of(2.7, 0.6)).build());
        while (robot.pose.x < 1.0) {
            robot.step();
        }
        robot.pose.set(robot.pose.x, robot.pose.y - 0.20, robot.pose.heading - 0.5);
        robot.run(6.0);
        robot.isAt(2.7, 0.6, 0, 0.04);
    }

    @Test
    public void itStopsBesideTheEndWhenThereIsNoRoomToCorrect() {
        Robot robot = new Robot(0.3, 0.75, 0);
        robot.follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(0.5, 0.6)).build());
        robot.run(4.0);
        assertEquals(0.5, robot.pose.x, 0.05);
        double missed = Math.hypot(robot.pose.x - 0.5, robot.pose.y - 0.6);
        assertTrue("missed by " + missed, missed > 0.05);
        assertEquals(missed, robot.follower.getDistanceToEndM(), 0.02);
    }

    @Test
    public void itStopsBeforeItChangesDirection() {
        Robot robot = new Robot(0.4, 0.6, 0);
        int[] events = {0};
        robot.follower.start(KodiPathChain.builder(robot.pose)
                .lineTo(Vec2d.of(1.6, 0.6)).withEndVelocity(1.0)
                .onProgress(0.5, Commands.runOnce(() -> events[0]++))
                .lineTo(Vec2d.of(0.6, 0.6)).withBackwardsHeading()
                .onDistanceRemaining(0.3, Commands.runOnce(() -> events[0] += 10))
                .build());
        double farthest = 0.0;
        while (robot.follower.isActive()) {
            robot.step();
            farthest = Math.max(farthest, robot.pose.x);
            assertTrue(robot.time < 8.0);
        }
        assertEquals(1.6, farthest, 0.05);
        robot.isAt(0.6, 0.6, 0, 0.04);
        assertEquals(11, events[0]);
    }

    @Test
    public void itDrivesThroughASmoothJoinButStopsAtACorner() {
        Robot smooth = new Robot(0.3, 0.6, 0);
        smooth.follower.start(KodiPathChain.builder(smooth.pose)
                .lineTo(Vec2d.of(1.3, 0.6)).withEndVelocity(1.2)
                .hermiteQuinticTo(Vec2d.of(2.3, 1.4), Vec2d.of(1.5, 0.0), Vec2d.of(0.0, 1.5))
                .build());
        double slowest = 9.0;
        while (smooth.follower.isActive()) {
            smooth.step();
            if (Math.abs(smooth.pose.x - 1.3) < 0.1) {
                slowest = Math.min(slowest, smooth.moving.vx);
            }
            assertTrue(smooth.time < 8.0);
        }
        assertTrue("slowest " + slowest, slowest > 0.8);
        smooth.isAt(2.3, 1.4, 90, 0.06);

        Robot corner = new Robot(0.3, 0.6, 0);
        corner.follower.start(KodiPathChain.builder(corner.pose)
                .lineTo(Vec2d.of(1.3, 0.6)).withEndVelocity(1.2)
                .lineTo(Vec2d.of(1.3, 1.6))
                .build());
        corner.run(8.0);
        corner.isAt(1.3, 1.6, 90, 0.05);
    }

    @Test
    public void itTurnsOnTheSpotToAHeading() {
        for (double goal : new double[] {90, -170, 5}) {
            Robot robot = new Robot(1.0, 1.0, 0);
            robot.follower.startTurn(Math.toRadians(goal), new PathConstraints());
            robot.step();
            assertEquals(Math.signum(goal), Math.signum(robot.wish.omega), 0.0);
            robot.run(4.0);
            robot.isAt(1.0, 1.0, goal, 0.001);
        }
        assertThrows(IllegalArgumentException.class,
                () -> new TankFollower().startTurn(Double.NaN, new PathConstraints()));
    }

    @Test
    public void aHeadingItCannotKeepIsRefused() {
        Pose2d start = Pose2d.of(0.3, 0.6, 0.0);
        KodiPathChain constant = KodiPathChain.builder(start).lineTo(Vec2d.of(1.0, 0.6))
                .lineTo(Vec2d.of(1.5, 0.6)).withConstantHeading(0.0).build();
        IllegalArgumentException problem = assertThrows(IllegalArgumentException.class,
                () -> TankFollower.requireDrivable(constant));
        assertTrue(problem.getMessage().contains("Segment 2"));
        TankFollower follower = new TankFollower();
        assertThrows(IllegalArgumentException.class, () -> follower.start(constant));
        assertFalse(follower.isActive());
        TankFollower.requireDrivable(curve(0));
    }

    @Test
    public void brokenNumbersStopTheRobotAndItGoesOnAfterwards() {
        TankFollower follower = new TankFollower();
        follower.start(curve(0));
        ChassisSpeeds out = ChassisSpeeds.of(1, 1, 1);
        follower.update(Pose2d.of(Double.NaN, 0.6, 0.0), null, DT, null, out);
        assertEquals(0.0, Math.abs(out.vx) + Math.abs(out.vy) + Math.abs(out.omega), 0.0);
        assertTrue(follower.isActive());
        ChassisSpeeds unknown = ChassisSpeeds.of(Double.NaN, 0.0, Double.POSITIVE_INFINITY);
        follower.update(Pose2d.of(0.3, 0.6, 0.0), unknown, Double.NaN, null, out);
        assertTrue(Double.isFinite(out.vx) && Double.isFinite(out.omega));
        follower.update(Pose2d.of(0.3, 0.6, 0.0), null, DT, null, out);
        assertTrue(out.vx > 0.0);
        follower.cancel();
        follower.update(Pose2d.of(0.3, 0.6, 0.0), null, DT, null, out);
        assertEquals(0.0, out.vx, 0.0);
        follower.start(null);
        assertTrue(follower.isFinished());
    }

    @Test
    public void aRobotHeldJustBeforeTheEndGivesUp() {
        TankFollower follower = new TankFollower();
        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6)).build());
        ChassisSpeeds out = new ChassisSpeeds();
        int loops = 0;
        while (follower.isActive()) {
            follower.update(Pose2d.of(1.4, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
            assertTrue(++loops < 80);
        }
        assertEquals(1.25 / DT, loops, 2.0);
        assertEquals(0.1, follower.getDistanceToEndM(), 1e-9);
    }

    private static int loopsWhileHeld(TankFollower follower, Pose2d pose) {
        ChassisSpeeds out = new ChassisSpeeds();
        int loops = 0;
        while (follower.isActive() && loops < 500) {
            follower.update(pose, new ChassisSpeeds(), DT, null, out);
            loops++;
        }
        return loops;
    }

    @Test
    public void aBlockedTurnGivesUp() {
        TankFollower follower = new TankFollower();
        follower.startTurn(Math.toRadians(90), new PathConstraints());
        assertEquals(1.25 / DT, loopsWhileHeld(follower, Pose2d.of(1.0, 1.0, 0.0)), 2.0);

        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6)).build());
        assertEquals(1.25 / DT, loopsWhileHeld(follower, Pose2d.of(1.45, 0.6, Math.PI)), 2.0);
    }

    @Test
    public void aBlockedTurnGivesUpWithoutMeasuredSpeed() {
        for (ChassisSpeeds unknown : new ChassisSpeeds[] {null, ChassisSpeeds.of(0.0, 0.0, Double.NaN)}) {
            TankFollower follower = new TankFollower();
            follower.startTurn(Math.toRadians(90), new PathConstraints());
            int loops = 0;
            while (follower.isActive() && loops < 500) {
                follower.update(Pose2d.of(1.0, 1.0, 0.0), unknown, DT, null, new ChassisSpeeds());
                loops++;
            }
            assertEquals(1.25 / DT, loops, 2.0);

            // A slow turn that really moves is not given up, also without a measured speed.
            Pose2d pose = new Pose2d();
            follower.startTurn(Math.toRadians(90), new PathConstraints());
            for (int i = 0; i < 130; i++) {
                pose.set(0.0, 0.0, 0.5 * DT * i);
                follower.update(pose, unknown, DT, null, new ChassisSpeeds());
                assertTrue(follower.isActive());
            }
        }
    }

    @Test
    public void theEndKeepsTheLimitsForSpeedAndAcceleration() {
        PathConstraints limits = new PathConstraints();
        limits.maxVelMPerS = 0.10;
        KodiPathChain path = KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6))
                .withConstraints(limits).build();
        ChassisSpeeds out = new ChassisSpeeds();
        TankFollower follower = new TankFollower();
        follower.start(path);
        for (int i = 0; i < 40; i++) { // 8 cm too far
            follower.update(Pose2d.of(1.58, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
            assertTrue("speed " + out.vx, out.vx <= 0.0 && out.vx >= -0.10 - 1e-9);
        }
        assertEquals(-0.10, out.vx, 1e-9);

        PathConstraints normal = new PathConstraints();
        double most = normal.maxAccelMPerS2 * DT + 1e-9;
        KodiPathChain shortPath = KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(0.42, 0.6)).build();
        follower.start(shortPath);
        double last = 0.0;
        for (int i = 0; i < 60 && follower.isActive(); i++) {
            // In front of the end first, then pushed over it: the robot has to turn back.
            follower.update(Pose2d.of(i < 20 ? 0.3 : 0.5, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
            double before = Math.signum(last) == Math.signum(out.vx) ? Math.abs(last) : 0.0;
            assertTrue("from " + last + " to " + out.vx, Math.abs(out.vx) - before <= most);
            last = out.vx;
        }
        assertTrue("backs up " + last, last < -0.1);
    }

    @Test
    public void itLooksAlongThePathWhereItStops() {
        TankFollower follower = new TankFollower();
        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6)).build());
        ChassisSpeeds out = new ChassisSpeeds();
        follower.update(Pose2d.of(1.49, 0.9, 0.0), new ChassisSpeeds(), DT, null, out);
        assertEquals(0.0, out.vx, 0.0);
        assertEquals(0.0, follower.getLastHeadingErrorRad(), 1e-9);
    }

    @Test
    public void aSegmentThatGaveUpDoesNotGiveItsSpeedToTheNext() {
        TankFollower follower = new TankFollower();
        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6))
                .lineTo(Vec2d.of(2.7, 0.6)).build());
        ChassisSpeeds out = new ChassisSpeeds();
        for (int i = 0; i < 200 && follower.getCurrentSegmentIndex() == 0; i++) {
            follower.update(Pose2d.of(1.4, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
        }
        assertEquals(1, follower.getCurrentSegmentIndex());
        follower.update(Pose2d.of(1.4, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
        assertEquals(new PathConstraints().maxAccelMPerS2 * DT, out.vx, 1e-9);
    }

    @Test
    public void settingsThatAreNotANumberAreNotTaken() {
        TankFollower follower = new TankFollower();
        follower.setEndTimeoutSec(Double.NaN);
        follower.setFlyByRadiusMeters(Double.NaN);
        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6)).build());
        assertEquals(1.25 / DT, loopsWhileHeld(follower, Pose2d.of(1.4, 0.6, 0.0)), 2.0);

        KodiPathSegment segment = curve(0).getSegment(0);
        assertThrows(IllegalArgumentException.class, () -> segment.withEndVelocity(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> segment.onProgress(Double.NaN, Commands.runOnce(() -> { })));
        assertThrows(IllegalArgumentException.class,
                () -> segment.onDistanceRemaining(Double.NaN, Commands.runOnce(() -> { })));
    }

    @Test
    public void theDistanceIsKnownWhenItDrivesOverTheEnd() {
        TankFollower follower = new TankFollower();
        follower.start(KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0)).lineTo(Vec2d.of(1.5, 0.6))
                .withEndVelocity(1.0).build());
        follower.update(Pose2d.of(1.45, 0.6, 0.0), null, DT, null, new ChassisSpeeds());
        assertTrue(follower.isFinished());
        assertEquals(0.05, follower.getDistanceToEndM(), 1e-9);
    }

    @Test
    public void theHelpAgainstFrictionDoesNotFightTheBraking() {
        PathConstraints limits = new PathConstraints();
        limits.kPHeading = 0.1;
        limits.kDHeading = 1.0;
        limits.minTurnStictionOmegaRadPerSec = 0.5;
        limits.turnStictionBreakawayOmegaRadPerSec = 0.3;
        TankFollower follower = new TankFollower();
        follower.startTurn(0.5, limits);
        ChassisSpeeds out = new ChassisSpeeds();
        follower.update(new Pose2d(), ChassisSpeeds.of(0.0, 0.0, 0.25), DT, null, out);
        assertEquals(-0.2, out.omega, 1e-9);
        follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
        assertEquals(0.5, out.omega, 1e-9);
    }

    @Test
    public void aTurnThatFrictionHoldsStartsAfterAll() {
        for (boolean known : new boolean[] {true, false}) {
            for (double goal : new double[] {8, -15, 40}) {
                for (double friction : new double[] {0.04, 0.10, 0.16, 0.22}) {
                    for (double lag : new double[] {0.05, 0.13, 0.20}) {
                        Robot robot = new Robot(1.0, 1.0, 0);
                        robot.startPower = friction;
                        robot.rubPower = 0.4 * friction;
                        robot.lag = lag;
                        robot.speedKnown = known;
                        robot.follower.startTurn(Math.toRadians(goal), new PathConstraints());
                        robot.run(4.0);
                        assertEquals("friction " + friction + " lag " + lag + " known " + known, goal,
                                Math.toDegrees(robot.pose.heading), 3.5);
                    }
                }
            }
        }
    }

    @Test
    public void aSmallestTurningSpeedOfZeroSwitchesTheHelpOff() {
        PathConstraints limits = new PathConstraints();
        limits.minTurnStictionOmegaRadPerSec = 0.0;
        TankFollower follower = new TankFollower();
        follower.startTurn(0.05, limits);
        ChassisSpeeds out = new ChassisSpeeds();
        for (int i = 0; i < 40; i++) {
            follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
            assertEquals(limits.kPHeading * 0.05, out.omega, 1e-9);
        }
    }

    @Test
    public void theHelpAgainstFrictionGrowsAndEnds() {
        PathConstraints limits = new PathConstraints();
        TankFollower follower = new TankFollower();
        follower.setEndTimeoutSec(9.0);
        follower.startTurn(0.05, limits);
        ChassisSpeeds out = new ChassisSpeeds();
        double last = 0.0;
        for (int i = 0; i < 150; i++) {
            follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
            assertTrue(out.omega >= last && out.omega <= 0.5 * limits.maxOmegaRadPerSec + 1e-9);
            last = out.omega;
        }
        assertEquals(0.5 * limits.maxOmegaRadPerSec, last, 1e-9);
        follower.update(new Pose2d(), ChassisSpeeds.of(0.0, 0.0, 0.5), DT, null, out);
        assertTrue("moving " + out.omega, Math.abs(out.omega) < 0.3);
        follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
        assertTrue("again " + out.omega, out.omega > 0.8 * last && out.omega < last);

        follower.startTurn(0.05, limits);
        follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
        assertEquals(limits.minTurnStictionOmegaRadPerSec, out.omega, 1e-9);
    }

    @Test
    public void aHeadingThatShakesDoesNotHideThatTheRobotStands() {
        PathConstraints limits = new PathConstraints();
        for (double shake : new double[] {0.003, 0.01}) {
            TankFollower follower = new TankFollower();
            follower.startTurn(Math.toRadians(6.0), limits);
            ChassisSpeeds out = new ChassisSpeeds();
            for (int i = 0; i < 40; i++) {
                follower.update(Pose2d.of(0.0, 0.0, i % 2 * shake), null, DT, null, out);
            }
            assertTrue("shake " + shake + " omega " + out.omega, out.omega > 1.5);
        }
    }

    @Test
    public void theHelpStartsAgainOnTheOtherSideOfTheGoal() {
        PathConstraints limits = new PathConstraints();
        TankFollower follower = new TankFollower();
        follower.startTurn(0.1, limits);
        ChassisSpeeds out = new ChassisSpeeds();
        for (int i = 0; i < 25; i++) {
            follower.update(new Pose2d(), new ChassisSpeeds(), DT, null, out);
        }
        assertEquals(0.5 * limits.maxOmegaRadPerSec, out.omega, 1e-9);
        follower.update(Pose2d.of(0.0, 0.0, 0.15), new ChassisSpeeds(), DT, null, out);
        assertEquals(-limits.minTurnStictionOmegaRadPerSec, out.omega, 1e-9);
    }

    @Test
    public void aNewTurnForgetsHowFastTheLastOneWas() {
        PathConstraints limits = new PathConstraints();
        TankFollower follower = new TankFollower();
        follower.startTurn(1.0, limits);
        ChassisSpeeds out = new ChassisSpeeds();
        follower.update(new Pose2d(), ChassisSpeeds.of(0.0, 0.0, 2.0), DT, null, out);
        follower.startTurn(0.05, limits);
        follower.update(new Pose2d(), null, 0.0, null, out);
        assertEquals(limits.minTurnStictionOmegaRadPerSec, out.omega, 1e-9);
    }

    @Test
    public void theHelpDoesNotGrowWhileItDrives() {
        PathConstraints limits = new PathConstraints();
        limits.maxVelMPerS = 0.4;
        TankFollower follower = new TankFollower();
        follower.start(KodiPathChain.builder(Pose2d.of(0.0, 0.0, 0.0)).lineTo(Vec2d.of(3.0, 0.0))
                .withConstraints(limits).build());
        ChassisSpeeds out = new ChassisSpeeds();
        for (int i = 0; i < 60; i++) {
            follower.update(Pose2d.of(0.008 * i, 0.0, -0.045), ChassisSpeeds.of(0.4, 0.0, 0.0), DT, null, out);
        }
        assertEquals(limits.minTurnStictionOmegaRadPerSec, out.omega, 1e-9);
    }

    @Test
    public void itStaysOnABendAlthoughItTurnsSlowly() {
        PathConstraints limits = new PathConstraints();
        limits.maxOmegaRadPerSec = 1.5;
        Robot robot = new Robot(0.3, 0.6, 0);
        robot.follower.start(KodiPathChain.builder(robot.pose)
                .hermiteQuinticTo(Vec2d.of(1.5, 1.4), Vec2d.of(1.6, 0.0), Vec2d.of(0.0, 1.6))
                .withConstraints(limits).build());
        double last = 0.0;
        double hardest = 0.0;
        while (robot.follower.isActive()) {
            robot.step();
            hardest = Math.max(hardest, (last - robot.wish.vx) / DT);
            last = robot.wish.vx;
            robot.farthestBeside = Math.max(robot.farthestBeside,
                    Math.abs(robot.follower.getLastSignedCrossTrackError()));
            assertTrue(robot.time < 8.0);
        }
        assertTrue("beside " + robot.farthestBeside + " braking " + hardest, robot.farthestBeside < 0.02);
        robot.isAt(1.5, 1.4, 90, 0.06);
    }

    @Test
    public void aSegmentCanGoBackToDrivingForward() {
        KodiPathSegment forward = curve(0).getSegment(0);
        double start = forward.startHeadingRad;
        double end = forward.endHeadingRad;
        forward.withBackwardsHeading().withHeadingTangent();
        assertEquals(start, forward.startHeadingRad, 1e-9);
        assertEquals(end, forward.endHeadingRad, 1e-9);
    }

    @Test
    public void anEventMayCancelThePath() {
        for (double at : new double[] {0.0, 0.5, 1.0}) {
            Robot robot = new Robot(0.3, 0.6, 0);
            robot.follower.start(KodiPathChain.builder(robot.pose).lineTo(Vec2d.of(1.5, 0.6))
                    .onProgress(at, Commands.runOnce(robot.follower::cancel)).build());
            robot.run(5.0);
            assertEquals(0.0, Math.abs(robot.wish.vx) + Math.abs(robot.wish.omega), 0.0);
            assertEquals(at == 0.0 ? DT : 0.5, robot.time, at == 0.0 ? 1e-9 : 2.0);
        }
    }

    @Test
    public void anEventAtTheVeryEndMayStartAnotherPath() {
        TankFollower follower = new TankFollower();
        Pose2d start = Pose2d.of(0.3, 0.6, 0.0);
        KodiPathChain second = KodiPathChain.builder(start).lineTo(Vec2d.of(0.3, 2.6)).build();
        follower.start(KodiPathChain.builder(start).lineTo(Vec2d.of(1.5, 0.6))
                .onProgress(1.0, Commands.runOnce(() -> follower.start(second)))
                .lineTo(Vec2d.of(2.5, 0.6)).build());
        ChassisSpeeds out = new ChassisSpeeds();
        for (int i = 0; i < 80; i++) { // held 10 cm before the end until the time is over
            follower.update(Pose2d.of(1.4, 0.6, 0.0), new ChassisSpeeds(), DT, null, out);
        }
        assertTrue(follower.isActive());
        assertEquals(0, follower.getCurrentSegmentIndex());
        assertEquals(Math.hypot(1.1, 2.0), follower.getDistanceToEndM(), 1e-9);
    }

    @Test
    public void itStopsAndTurnsRoundToGoOnBackwards() {
        Robot robot = new Robot(0.4, 0.6, 0);
        robot.follower.start(KodiPathChain.builder(robot.pose)
                .lineTo(Vec2d.of(1.4, 0.6)).withEndVelocity(1.0)
                .lineTo(Vec2d.of(2.4, 0.6)).withBackwardsHeading()
                .build());
        double slowest = 9.0;
        while (robot.follower.getCurrentSegmentIndex() == 0) {
            robot.step();
            slowest = robot.time > 0.5 ? Math.min(slowest, Math.abs(robot.moving.vx)) : slowest;
            assertTrue(robot.time < 5.0);
        }
        assertTrue("still " + slowest, slowest < 0.1);
        robot.run(6.0);
        robot.isAt(2.4, 0.6, 180, 0.04);
    }

    @Test
    public void theLoopCreatesNoGarbage() throws Exception {
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        Object id = Thread.currentThread().getId();
        TankFollower follower = new TankFollower();
        KodiPathChain path = curve(0);
        Pose2d pose = new Pose2d();
        ChassisSpeeds moving = ChassisSpeeds.of(0.8, 0.0, 0.1);
        ChassisSpeeds out = new ChassisSpeeds();
        long least = Long.MAX_VALUE;
        for (int round = 0; round < 6; round++) {
            follower.start(path);
            long before = (Long) allocated.invoke(bean, id);
            for (int i = 0; i < 10_000; i++) {
                pose.set(0.4 + 0.00005 * i, 0.65, 0.2);
                follower.update(pose, moving, 0.01, null, out);
            }
            least = Math.min(least, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue(least + " bytes", least < 1_000);
    }
}
