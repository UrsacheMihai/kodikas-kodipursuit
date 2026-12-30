package org.kodikas.ftclib.kodipursuit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/** Checks that a builder never drops a segment or a trigger without telling. */
public class PathBuilderLimitsTest {

    @Test
    public void tooManySegmentsAreRefused() {
        KodiPathChain.Builder builder = KodiPathChain.builder(new Pose2d());
        for (int i = 1; i <= KodiPathChain.MAX_SEGMENTS; i++) {
            builder.lineTo(Vec2d.of(0.1 * i, 0.0));
        }
        assertEquals(KodiPathChain.MAX_SEGMENTS, builder.build().size());
        try {
            builder.lineTo(Vec2d.of(9.0, 0.0));
        } catch (IllegalStateException expected) {
            return;
        }
        fail("segment dropped");
    }

    @Test
    public void tooManyTriggersAreRefused() {
        KodiPathSegment segment = new KodiPathSegment(
                CubicBezier.fromLine(new Vec2d(), Vec2d.of(1.0, 0.0)));
        for (int i = 0; i < KodiPathSegment.MAX_TRIGGERS; i++) {
            segment.onProgress(0.5, Commands.idle()).onDistanceRemaining(0.5, Commands.idle());
        }
        int refused = 0;
        try {
            segment.onProgress(0.5, Commands.idle());
        } catch (IllegalStateException expected) {
            refused++;
        }
        try {
            segment.onDistanceRemaining(0.5, Commands.idle());
        } catch (IllegalStateException expected) {
            refused++;
        }
        assertEquals(2, refused);
    }

    @Test
    public void aTargetLockHandsItsRealHeadingToTheNextSegment() {
        KodiPathChain chain = KodiPathChain.builder(new Pose2d())
                .lineTo(Vec2d.of(1.0, 0.0))
                .withTargetLock(Vec2d.of(1.0, 2.0))
                .lineTo(Vec2d.of(2.0, 0.0))
                .withLinearHeading(Math.PI)
                .build();
        assertEquals(Math.PI / 2.0, chain.getSegment(0).endHeadingRad, 1.0e-9);
        assertEquals(Math.PI / 2.0, chain.getSegment(1).startHeadingRad, 1.0e-9);
    }

    /** A lock point on the end of the segment has no direction, so the driving direction counts. */
    @Test
    public void aTargetOnTheEndPointUsesTheDrivingDirection() {
        KodiPathChain chain = KodiPathChain.builder(new Pose2d())
                .lineTo(Vec2d.of(1.0, 0.0))
                .withTargetLock(Vec2d.of(1.0, 2.0))
                .withTargetLock(Vec2d.of(1.0, 0.0))
                .build();
        assertEquals(0.0, chain.getSegment(0).endHeadingRad, 1.0e-9);
    }
}
