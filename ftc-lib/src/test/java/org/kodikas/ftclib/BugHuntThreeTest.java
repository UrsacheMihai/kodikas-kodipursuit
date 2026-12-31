package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiOpMode;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.PursuitFollower;

public class BugHuntThreeTest {
    private static final double DT = 0.01;

    private final ChassisSpeeds out = new ChassisSpeeds();

    private static KodiPathChain straight(double fromX, double... toX) {
        KodiPathChain.Builder builder = KodiPathChain.builder(new Pose2d(fromX, 0.0, 0.0));
        for (double x : toX) {
            builder.lineTo(new Vec2d(x, 0.0)).withConstantHeading(0.0);
        }
        return builder.build();
    }

    /** Drives with motors that react late. Returns the pose at the end. */
    private Pose2d drive(PursuitFollower follower, Pose2d from, double lagSec, double seconds, boolean measured) {
        Pose2d pose = new Pose2d(from.x, from.y, from.heading);
        ChassisSpeeds speed = new ChassisSpeeds();
        double share = 1.0 - Math.exp(-DT / lagSec);
        for (int i = 0; i < seconds / DT && !follower.isFinished(); i++) {
            follower.update(pose, measured ? speed : null, DT, out);
            speed.vx += (out.vx - speed.vx) * share;
            speed.vy += (out.vy - speed.vy) * share;
            speed.omega += (out.omega - speed.omega) * share;
            double cos = Math.cos(pose.heading);
            double sin = Math.sin(pose.heading);
            pose.x += (speed.vx * cos - speed.vy * sin) * DT;
            pose.y += (speed.vx * sin + speed.vy * cos) * DT;
            pose.heading += speed.omega * DT;
        }
        return pose;
    }

    @Test
    public void aPathEventMayStartAnotherPath() {
        for (double when : new double[] {0.5, 1.0}) {
            for (double[] second : new double[][] {{2.0}, {1.5, 2.0}}) {
                PursuitFollower follower = new PursuitFollower();
                KodiPathChain next = straight(1.0, second);
                boolean[] started = {false};
                Command startNext = Commands.runOnce(() -> {
                    started[0] = true;
                    follower.start(next);
                });
                KodiPathChain first = KodiPathChain.builder(new Pose2d(0.0, 0.0, 0.0))
                        .lineTo(new Vec2d(1.0, 0.0)).withConstantHeading(0.0)
                        .onProgress(when, startNext).build();
                follower.start(first);
                Pose2d pose = new Pose2d(0.0, 0.0, 0.0);
                for (int i = 0; i < 2000 && !follower.isFinished(); i++) {
                    boolean before = started[0];
                    follower.update(pose, null, DT, out);
                    if (started[0] && !before) {
                        assertTrue(follower.isActive());
                        assertEquals(0, follower.getCurrentSegmentIndex());
                        assertEquals(0.0, out.vx, 0.0);
                    }
                    pose.x += out.vx * DT;
                    pose.y += out.vy * DT;
                }
                assertTrue(started[0]);
                assertTrue(follower.isFinished());
                assertEquals(2.0, pose.x, 0.03);
            }
        }
    }

    @Test
    public void aPathEventThatCancelsStopsAtOnce() {
        PursuitFollower follower = new PursuitFollower();
        follower.start(KodiPathChain.builder(new Pose2d(0.0, 0.0, 0.0))
                .lineTo(new Vec2d(1.0, 0.0)).withConstantHeading(0.0)
                .onProgress(0.5, Commands.runOnce(follower::cancel)).build());
        follower.update(new Pose2d(0.4, 0.0, 0.0), null, DT, out);
        assertTrue(out.vx > 0.0);
        follower.update(new Pose2d(0.6, 0.0, 0.0), null, DT, out);
        assertTrue(follower.isFinished());
        assertEquals(0.0, Math.abs(out.vx) + Math.abs(out.vy) + Math.abs(out.omega), 0.0);
    }

    @Test
    public void completingASegmentWhoseEventStartsAPathKeepsThatPath() {
        PursuitFollower follower = new PursuitFollower();
        KodiPathChain next = straight(1.0, 1.5, 2.0);
        follower.start(KodiPathChain.builder(new Pose2d(0.0, 0.0, 0.0))
                .lineTo(new Vec2d(1.0, 0.0)).withConstantHeading(0.0)
                .onProgress(1.0, Commands.runOnce(() -> follower.start(next))).build());
        assertFalse(follower.completeCurrentSegment(null));
        assertTrue(follower.isActive());
        assertEquals(0, follower.getCurrentSegmentIndex());
    }

    @Test
    public void pastTheEndTheRobotComesBack() {
        for (double past : new double[] {0.05, 0.20, 0.60}) {
            for (double side : new double[] {0.0, 0.15}) {
                PursuitFollower follower = new PursuitFollower();
                follower.start(straight(0.0, 1.0));
                follower.update(new Pose2d(0.8, 0.0, 0.0), null, DT, out);
                follower.update(new Pose2d(1.0 + past, side, 0.0), new ChassisSpeeds(), DT, out);
                assertTrue("past " + past + " gives " + out.vx, out.vx < 0.0);
                Pose2d end = drive(follower, new Pose2d(1.0 + past, side, 0.0), 0.1, 8.0, true);
                assertTrue("past " + past + " side " + side, follower.isFinished());
                assertEquals(1.0, end.x, 0.06);
                assertEquals(0.0, end.y, 0.06);
            }
        }
        for (double lagSec : new double[] {0.05, 0.10, 0.15}) {
            for (boolean measured : new boolean[] {true, false}) {
                PursuitFollower follower = new PursuitFollower();
                follower.start(straight(0.0, 1.0));
                Pose2d end = drive(follower, new Pose2d(0.0, 0.0, 0.0), lagSec, 10.0, measured);
                assertTrue("lag " + lagSec + " measured " + measured + " x " + end.x, follower.isFinished());
                assertEquals(1.0, end.x, 0.07);
            }
        }
    }

    @Test
    public void theLongWayBackDoesNotUseUpTheTimeForCorrecting() {
        PursuitFollower follower = new PursuitFollower();
        follower.start(straight(0.0, 1.0));
        ChassisSpeeds driving = new ChassisSpeeds(-0.5, 0.0, 0.0);
        double x = 2.0;
        follower.update(new Pose2d(x, 0.0, 0.0), new ChassisSpeeds(), DT, out);
        while (x > 1.05) {
            x -= 0.5 * DT;
            follower.update(new Pose2d(x, 0.0, 0.0), driving, DT, out);
            assertFalse("finished at " + x + " while still driving", follower.isFinished());
        }
    }

    @Test
    public void aTurnOnTheSpotAlsoEndsWhenTheRobotStandsBesideItsPoint() {
        for (double away : new double[] {0.0, 0.10, 0.20, 0.50}) {
            for (int direction = 0; direction < 8; direction++) {
                PursuitFollower follower = new PursuitFollower();
                follower.start(KodiPathChain.builder(new Pose2d(1.0, 1.0, 0.0))
                        .lineTo(new Vec2d(1.0, 1.0)).withLinearHeading(Math.PI / 2.0).build());
                double angle = direction * Math.PI / 4.0;
                Pose2d end = drive(follower, new Pose2d(
                        1.0 + away * Math.cos(angle), 1.0 + away * Math.sin(angle), 0.0), 0.1, 6.0, true);
                assertTrue("away " + away + " direction " + direction, follower.isFinished());
                assertEquals(0.0, Math.hypot(end.x - 1.0, end.y - 1.0), 0.06);
                assertEquals(Math.PI / 2.0, end.heading, 0.12);
            }
        }
    }

    /** Runs until it is ended and remembers what happened to it. */
    private static class Recorder implements Command {
        final int mask;
        int executed;
        int ended;
        boolean owns;
        Runnable atEnd = () -> { };

        Recorder(int mask) {
            this.mask = mask;
        }

        @Override
        public int requirementsMask() {
            return mask;
        }

        @Override
        public void init() {
            owns = true;
        }

        @Override
        public void execute(double dtSeconds) {
            executed++;
        }

        @Override
        public boolean isFinished() {
            return false;
        }

        @Override
        public void end(boolean interrupted) {
            owns = false;
            ended++;
            atEnd.run();
        }
    }

    private static Subsystem subsystem(int id) {
        return new Subsystem() {
            @Override
            public int subsystemId() {
                return id;
            }
        };
    }

    @Test
    public void aDefaultCommandWaitsForAllItsSubsystems() {
        KodiScheduler scheduler = new KodiScheduler();
        Recorder both = new Recorder(0b11);
        Recorder intake = new Recorder(0b10);
        scheduler.registerSubsystem(subsystem(1));
        scheduler.setDefaultCommand(subsystem(0), both);
        scheduler.schedule(intake);
        for (int i = 0; i < 3; i++) {
            scheduler.tick(DT);
        }
        assertEquals(3, intake.executed);
        assertEquals(0, both.executed);
        scheduler.cancel(intake);
        scheduler.tick(DT);
        assertEquals(1, both.executed);
        assertEquals(0b11, scheduler.getClaimedMask());
    }

    @Test
    public void aCommandScheduledWhileAnotherEndsNeverSharesItsSubsystem() {
        KodiScheduler scheduler = new KodiScheduler();
        Recorder old = new Recorder(0b1);
        Recorder wanted = new Recorder(0b1);
        Recorder recovery = new Recorder(0b1);
        Recorder elsewhere = new Recorder(0b10);
        old.atEnd = () -> {
            scheduler.schedule(recovery);
            scheduler.schedule(elsewhere);
        };
        scheduler.schedule(old);
        scheduler.schedule(wanted);
        assertTrue(scheduler.isScheduled(wanted));
        assertFalse(scheduler.isScheduled(recovery));
        assertTrue(scheduler.isScheduled(elsewhere));
        assertEquals(2, scheduler.getActiveCommandCount());
        scheduler.cancel(wanted);
        assertEquals(0b10, scheduler.getClaimedMask());
        scheduler.schedule(old);
        scheduler.cancel(old);
        assertTrue(scheduler.isScheduled(recovery));
    }

    @Test
    public void theNewCommandKeepsItsPlaceWhenAllPlacesAreTaken() {
        KodiScheduler scheduler = new KodiScheduler();
        Recorder old = new Recorder(0b1);
        Recorder wanted = new Recorder(0b1);
        Recorder extra = new Recorder(0b10);
        old.atEnd = () -> scheduler.schedule(extra);
        scheduler.schedule(old);
        for (int i = 1; i < KodiScheduler.MAX_ACTIVE_COMMANDS; i++) {
            scheduler.schedule(new Recorder(0));
        }
        scheduler.schedule(wanted);
        assertTrue(scheduler.isScheduled(wanted));
        assertFalse(scheduler.isScheduled(extra));
        assertEquals(KodiScheduler.MAX_ACTIVE_COMMANDS, scheduler.getActiveCommandCount());
    }

    @Test
    public void nothingStartsWhileEverythingIsCancelled() {
        KodiScheduler scheduler = new KodiScheduler();
        Recorder first = new Recorder(0b1);
        Recorder recovery = new Recorder(0b1);
        Recorder free = new Recorder(0);
        first.atEnd = () -> {
            scheduler.schedule(recovery);
            scheduler.schedule(free);
        };
        scheduler.schedule(first);
        scheduler.schedule(new Recorder(0b10));
        scheduler.cancelAll();
        assertFalse(recovery.owns || free.owns);
        assertEquals(0, scheduler.getActiveCommandCount());
        scheduler.tick(DT);
        assertEquals(0, recovery.executed + free.executed);
        scheduler.schedule(recovery);
        assertTrue(scheduler.isScheduled(recovery));
    }

    @Test
    public void aFailingCommandDoesNotKeepTheOthersFromEnding() {
        RuntimeException broken = new IllegalStateException("hub");
        RuntimeException brokenToo = new IllegalStateException("motor");
        List<Recorder> all = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            all.add(new Recorder(1 << i));
        }
        all.get(0).atEnd = () -> { throw broken; };
        all.get(3).atEnd = () -> { throw broken; };
        all.get(6).atEnd = () -> { throw brokenToo; };
        boolean[] stopped = {false};
        KodiOpMode mode = new KodiOpMode() {
            @Override
            protected void onInit() {
                scheduler.schedule(all.get(0));
                scheduler.schedule(all.get(1));
                scheduler.schedule(all.get(2));
                scheduler.schedule(Commands.parallel(all.get(3), all.get(4), all.get(5)));
                scheduler.schedule(Commands.race(all.get(6), all.get(7), all.get(8)));
            }

            @Override
            protected void onStop() {
                stopped[0] = true;
            }
        };
        mode.initialize();
        mode.startMatch();
        mode.tickLoop(DT);
        RuntimeException thrown = assertThrows(RuntimeException.class, mode::stopMatch);
        assertSame(broken, thrown);
        assertSame(brokenToo, thrown.getSuppressed()[0]);
        assertEquals(1, thrown.getSuppressed().length);
        for (Recorder one : all) {
            assertEquals(1, one.ended);
        }
        assertTrue(stopped[0]);
        assertFalse(mode.isStarted());
        assertEquals(0, mode.getScheduler().getClaimedMask());
        mode.getScheduler().cancelAll();
    }
}
