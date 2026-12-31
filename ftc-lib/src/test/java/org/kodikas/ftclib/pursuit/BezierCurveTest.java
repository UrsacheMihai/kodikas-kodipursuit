package org.kodikas.ftclib.pursuit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.kodikas.ftclib.math.Vec2d;

public class BezierCurveTest {
    /** A curve from three small formulas, so the shared maths is tested alone. */
    private static BezierCurve curve(Part at, Part first, Part second) {
        return new BezierCurve() {
            @Override
            public void evalInto(double t, Vec2d target) {
                at.into(t, target);
            }

            @Override
            public void deriv1Into(double t, Vec2d target) {
                first.into(t, target);
            }

            @Override
            public void deriv2Into(double t, Vec2d target) {
                second.into(t, target);
            }
        };
    }

    private interface Part {
        void into(double t, Vec2d target);
    }

    private static BezierCurve circle(double radius, double side) {
        return curve(
                (t, v) -> v.set(radius * Math.cos(t), side * radius * Math.sin(t)),
                (t, v) -> v.set(-radius * Math.sin(t), side * radius * Math.cos(t)),
                (t, v) -> v.set(-radius * Math.cos(t), -side * radius * Math.sin(t)));
    }

    @Test
    public void aCircleBendsByOneOverItsRadius() {
        for (double t = 0.0; t <= 1.0; t += 0.1) {
            assertEquals("to the left", 2.0, circle(0.5, 1.0).curvature(t), 1.0e-9);
            assertEquals("to the right", -0.5, circle(2.0, -1.0).curvature(t), 1.0e-9);
            assertEquals(0.5, circle(0.5, 1.0).speed(t), 1.0e-12);
        }
    }

    @Test
    public void tangentAndNormalHaveLengthOneAndAreSquare() {
        Vec2d tangent = new Vec2d();
        Vec2d normal = new Vec2d();
        BezierCurve curve = circle(3.0, 1.0);
        for (double t = 0.0; t <= 1.0; t += 0.1) {
            curve.unitTangentInto(t, tangent);
            curve.unitNormalLeftInto(t, normal);
            assertEquals(1.0, tangent.norm(), 1.0e-12);
            assertEquals(1.0, normal.norm(), 1.0e-12);
            assertEquals(-Math.sin(t), tangent.x, 1.0e-12);
            assertEquals("the middle of the circle is on the left", -Math.cos(t), normal.x, 1.0e-12);
        }
    }

    @Test
    public void aCurveThatStartsOrEndsStandingStillStillHasADirection() {
        Vec2d tangent = new Vec2d();
        // x = t^2 starts with speed 0, x = 1 - (1 - t)^2 ends with speed 0.
        curve((t, v) -> v.set(t * t, 0.0), (t, v) -> v.set(2.0 * t, 0.0), (t, v) -> v.set(2.0, 0.0))
                .unitTangentInto(0.0, tangent);
        assertEquals(1.0, tangent.x, 1.0e-12);
        BezierCurve ending = curve((t, v) -> v.set(1.0 - (1.0 - t) * (1.0 - t), 0.0),
                (t, v) -> v.set(2.0 * (1.0 - t), 0.0), (t, v) -> v.set(-2.0, 0.0));
        ending.unitTangentInto(1.0, tangent);
        assertEquals("still forward, not back", 1.0, tangent.x, 1.0e-12);
        assertEquals("no bend instead of a division by zero", 0.0, ending.curvature(1.0), 0.0);
        // y = t^3: speed and its change are both 0 at the start.
        curve((t, v) -> v.set(0.0, t * t * t), (t, v) -> v.set(0.0, 3.0 * t * t), (t, v) -> v.set(0.0, 6.0 * t))
                .unitTangentInto(0.0, tangent);
        assertEquals(1.0, tangent.y, 1.0e-12);
    }

    @Test
    public void aRealCubicAgreesWithItsOwnPoints() {
        CubicBezier cubic = new CubicBezier(new Vec2d(0.0, 0.0), new Vec2d(1.0, 0.0),
                new Vec2d(1.0, 1.0), new Vec2d(2.0, 1.0));
        Vec2d before = new Vec2d();
        Vec2d after = new Vec2d();
        double h = 1.0e-5;
        for (double t = 0.1; t < 0.95; t += 0.1) {
            cubic.evalInto(t - h, before);
            cubic.evalInto(t + h, after);
            assertEquals(before.distanceTo(after) / (2.0 * h), cubic.speed(t), 1.0e-6);
        }
        assertTrue(cubic.curvature(0.2) > 0.0);
        assertTrue(cubic.curvature(0.8) < 0.0);
        assertEquals(0.0, cubic.curvature(0.5), 1.0e-9);
    }
}
