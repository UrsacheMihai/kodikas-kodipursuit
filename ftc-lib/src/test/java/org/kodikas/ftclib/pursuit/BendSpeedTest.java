package org.kodikas.ftclib.pursuit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/** A robot that looks along the path must be able to turn as fast as the bend asks for. */
public class BendSpeedTest {
    private static final double SLOW_TURN = 1.5;

    private static PathConstraints slowTurn() {
        PathConstraints limits = new PathConstraints();
        limits.maxOmegaRadPerSec = SLOW_TURN;
        return limits;
    }

    private static KodiPathChain.Builder bend() {
        return KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0))
                .hermiteQuinticTo(Vec2d.of(1.5, 1.4), Vec2d.of(1.6, 0.0), Vec2d.of(0.0, 1.6))
                .withConstraints(slowTurn());
    }

    @Test
    public void theRobotBrakesBeforeTheBend() {
        KodiPathSegment segment = bend().build().getSegment(0);
        ArcLengthTable table = segment.arcLengthTable;
        PathConstraints limits = segment.constraints;
        VelocityEnvelope envelope = new VelocityEnvelope();
        double lastSpeed = Double.NaN;
        double lastS = 0.0;
        boolean limited = false;
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            double s = table.sAtT(t);
            double speed = envelope.computeTargetSpeed(segment.curve, table, t, limits, 1.0, true);
            double plain = envelope.computeTargetSpeed(segment.curve, table, t, limits, 1.0, false);
            assertEquals(envelope.computeTargetSpeed(segment.curve, table, t, limits, 1.0), plain, 0.0);
            assertTrue(speed <= plain);
            limited |= speed < plain - 0.1;
            assertTrue("t " + t, speed * Math.abs(segment.curve.curvature(t)) <= 0.8 * SLOW_TURN + 1.0e-9);
            if (i > 0) {
                double reachable = Math.sqrt(speed * speed + 2.0 * limits.maxDecelMPerS2 * (s - lastS));
                assertTrue("t " + t + " from " + lastSpeed + " to " + speed, lastSpeed <= reachable + 0.02);
            }
            lastSpeed = speed;
            lastS = s;
        }
        assertTrue(limited);
    }

    private static double commanded(KodiPathChain path, double heading) {
        PursuitFollower follower = new PursuitFollower();
        follower.start(path);
        BezierCurve curve = path.getSegment(0).curve;
        Vec2d point = new Vec2d();
        ChassisSpeeds out = new ChassisSpeeds();
        double most = 0.0;
        for (int i = 0; i <= 90; i++) {
            double t = i / 100.0;
            curve.evalInto(t, point);
            follower.update(Pose2d.of(point.x, point.y, heading), ChassisSpeeds.of(1.6, 0.0, 0.0), 0.02, null, out);
            most = Math.max(most, follower.getCommandedSpeedMPerS() * Math.abs(curve.curvature(follower.getCurrentT())));
        }
        return most;
    }

    @Test
    public void onlyARobotThatTurnsWithThePathIsSlower() {
        assertTrue(commanded(bend().withHeadingTangent().build(), 0.0) <= 0.8 * SLOW_TURN + 1.0e-6);
        assertTrue(commanded(bend().withBackwardsHeading().build(), Math.PI) <= 0.8 * SLOW_TURN + 1.0e-6);
        assertTrue(commanded(bend().withConstantHeading(0.0).build(), 0.0) > 0.8 * SLOW_TURN + 0.2);
    }

    @Test
    public void theSegmentBeforeATightBendEndsSlowEnough() {
        KodiPathChain path = KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0))
                .lineTo(Vec2d.of(1.3, 0.6)).withEndVelocity(1.5)
                .cubicTo(Vec2d.of(1.6, 0.6), Vec2d.of(1.6, 0.7), Vec2d.of(1.6, 1.2)).withConstraints(slowTurn())
                .build();
        KodiPathSegment next = path.getSegment(1);
        double end = path.getSegment(0).endVelocityMPerS;
        double plain = new VelocityEnvelope().computeTargetSpeed(next.curve, next.arcLengthTable, 0.0,
                next.constraints, 0.0, false);
        assertTrue("end " + end + " plain " + plain, end < Math.min(1.5, plain) - 0.05);
        assertEquals(new VelocityEnvelope().computeTargetSpeed(next.curve, next.arcLengthTable, 0.0,
                next.constraints, 0.0, true), end, 1.0e-9);
    }

    @Test
    public void aTurningSpeedOfZeroStillGivesANumber() {
        KodiPathSegment segment = bend().build().getSegment(0);
        segment.constraints.maxOmegaRadPerSec = 0.0;
        double speed = new VelocityEnvelope().computeTargetSpeed(segment.curve, segment.arcLengthTable, 0.5,
                segment.constraints, 0.0, true);
        assertTrue("speed " + speed, speed >= 0.0 && speed < 0.01);
    }

    @Test
    public void normalPathsAreJustAsFastAsBefore() {
        KodiPathSegment segment = KodiPathChain.builder(Pose2d.of(0.3, 0.6, 0.0))
                .hermiteQuinticTo(Vec2d.of(1.5, 1.4), Vec2d.of(1.6, 0.0), Vec2d.of(0.0, 1.6)).build().getSegment(0);
        VelocityEnvelope envelope = new VelocityEnvelope();
        for (int i = 0; i <= 50; i++) {
            assertEquals(envelope.computeTargetSpeed(segment.curve, segment.arcLengthTable, i / 50.0,
                            segment.constraints, 0.0, false),
                    envelope.computeTargetSpeed(segment.curve, segment.arcLengthTable, i / 50.0,
                            segment.constraints, 0.0, true), 0.0);
        }
    }
}
