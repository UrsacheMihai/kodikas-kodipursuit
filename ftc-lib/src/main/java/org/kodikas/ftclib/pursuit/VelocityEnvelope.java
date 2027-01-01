package org.kodikas.ftclib.pursuit;

import org.kodikas.ftclib.math.Vec2d;

/**
 * Analytical Curvature Dynamic Braking and Forward-Horizon Lookahead Velocity Envelope Solver.
 *
 * <p>Computes the maximum dynamically feasible translational speed {@code v_cmd(t^*)} that
 * simultaneously respects:</p>
 * <ol>
 *   <li>Maximum velocity constraint {@code v_max},</li>
 *   <li>Instantaneous and lookahead centripetal lateral acceleration limit {@code a_lat <= a_lat,max}:
 *       {@code v <= sqrt(a_lat,max / max(|kappa(s)|, 1e-5) + 2 * a_decel * (s - s(t^*)))} across all
 *       forward LUT samples {@code s >= s(t^*)},</li>
 *   <li>Terminal deceleration envelope to segment end velocity {@code v_end}:
 *       {@code v <= sqrt(v_end^2 + 2 * a_decel * s_rem)},</li>
 *   <li>For a robot that looks along the path, the turning speed limit {@code v <= 0.8 * omega_max / |kappa(s)|},
 *       with the same lookahead.</li>
 * </ol>
 * <p>Also evaluates centripetal normal slip-compensation feedforward {@code k_cent * v^2 * kappa(t^*) * N(t^*)}.
 * Executes in {@code O(N)} over the pre-allocated LUT with {@code 0 bytes/tick} heap allocations.</p>
 */
public final class VelocityEnvelope {
    private static final double MIN_CURVATURE_GUARD = 1e-5;
    /** The rest of the turning speed stays free for corrections. */
    private static final double TURNING_SHARE = 0.8;

    /**
     * Computes the target translational speed {@code v_cmd(t^*)} in meters/second at projected
     * parameter {@code tStar} with zero heap allocations.
     *
     * @param curve            active Bezier spline
     * @param table            pre-integrated arc-length and curvature lookup table
     * @param tStar            current projected parameter {@code t^* in [0, 1]}
     * @param constraints      segment kinematic and dynamic constraints
     * @param endVelocityMPerS desired velocity at the end of the segment {@code t = 1.0}
     * @return dynamically constrained target speed in meters/second
     */
    public double computeTargetSpeed(
            BezierCurve curve,
            ArcLengthTable table,
            double tStar,
            PathConstraints constraints,
            double endVelocityMPerS) {
        return computeTargetSpeed(curve, table, tStar, constraints, endVelocityMPerS, false);
    }

    /**
     * The same, but a robot that looks along the path also gets slower where the bend asks for more turning
     * than 80 percent of {@link PathConstraints#maxOmegaRadPerSec}. It brakes before the bend. The rest of the
     * turning speed stays free for corrections.
     *
     * @param curve            curve of the segment
     * @param table            its lengths and bends
     * @param tStar            place on the curve, from 0 to 1
     * @param constraints      limits of the segment
     * @param endVelocityMPerS wanted speed at the end of the segment in m/s
     * @param turnsWithPath    true if the robot looks along the path, forward or backwards
     * @return highest safe speed in m/s
     */
    public double computeTargetSpeed(
            BezierCurve curve,
            ArcLengthTable table,
            double tStar,
            PathConstraints constraints,
            double endVelocityMPerS,
            boolean turnsWithPath) {
        double omegaMax = turnsWithPath
                ? TURNING_SHARE * Math.max(constraints.maxOmegaRadPerSec, 1e-3) : Double.POSITIVE_INFINITY;
        double vMax = constraints.maxVelMPerS;
        double aDecel = Math.max(constraints.maxDecelMPerS2, 1e-3);
        double aLatMax = Math.max(constraints.maxLateralAccelMPerS2, 1e-3);

        double sCurr = table.sAtT(tStar);
        double sTotal = table.totalLength();
        double sRem = Math.max(0.0, sTotal - sCurr);

        double vEnd = Math.max(0.0, endVelocityMPerS);
        double vTermLimit = Math.sqrt(vEnd * vEnd + 2.0 * aDecel * sRem);

        double kappaNow = Math.abs(curve.curvature(tStar));
        double vCurvNow = Math.sqrt(bendSpeedSquared(kappaNow, aLatMax, omegaMax));

        double vCmd = Math.min(vMax, Math.min(vTermLimit, vCurvNow));

        int n = table.sampleCount();
        int startIdx = (int) (tStar * (n - 1));
        if (startIdx < 0) {
            startIdx = 0;
        }
        for (int i = startIdx; i < n; i++) {
            double sSample = table.getSampleS(i);
            if (sSample < sCurr) {
                continue;
            }
            double ds = sSample - sCurr;
            double absKappa = Math.abs(table.getSampleKappa(i));
            double vAtSampleSq = bendSpeedSquared(absKappa, aLatMax, omegaMax);
            double vLookahead = Math.sqrt(vAtSampleSq + 2.0 * aDecel * ds);
            if (vLookahead < vCmd) {
                vCmd = vLookahead;
            }
        }

        return Math.max(0.0, vCmd);
    }

    private static double bendSpeedSquared(double absKappa, double aLatMax, double omegaMax) {
        double kappa = Math.max(absKappa, MIN_CURVATURE_GUARD);
        double turning = omegaMax / kappa;
        return Math.min(aLatMax / kappa, turning * turning);
    }

    static boolean turnsWithPath(KodiPathSegment segment) {
        return segment.headingMode == HeadingController.HeadingMode.TANGENT
                || segment.headingMode == HeadingController.HeadingMode.BACKWARDS;
    }

    /**
     * Computes the maximum dynamically feasible entry speed at {@code t = 0.0} of {@code segment}
     * that respects its length, max deceleration, curvature profile, and terminal velocity.
     *
     * @param segment target segment
     * @return maximum achievable entry speed in meters/second
     */
    public double maxAchievableEntrySpeed(KodiPathSegment segment) {
        if (segment == null) {
            return 0.0;
        }
        return computeTargetSpeed(
                segment.curve,
                segment.arcLengthTable,
                0.0,
                segment.constraints,
                segment.endVelocityMPerS,
                turnsWithPath(segment));
    }

    /**
     * Enforces backward cross-segment braking consistency across a multi-segment chain in-place.
     *
     * @param segments pre-allocated segment array
     * @param count    active segment count
     */
    public static void enforceCrossSegmentBraking(KodiPathSegment[] segments, int count) {
        if (segments == null || count < 2) {
            return;
        }
        VelocityEnvelope solver = new VelocityEnvelope();
        for (int i = count - 2; i >= 0; i--) {
            KodiPathSegment curr = segments[i];
            KodiPathSegment next = segments[i + 1];
            if (curr != null && next != null && curr.endVelocityMPerS > 0.0) {
                double maxEntry = solver.maxAchievableEntrySpeed(next);
                if (curr.endVelocityMPerS > maxEntry) {
                    curr.endVelocityMPerS = maxEntry;
                }
            }
        }
    }

    /**
     * Computes the centripetal normal feedforward correction vector
     * {@code a_cent,ff = k_cent * v^2 * kappa(t^*) * N(t^*)} into {@code outFeedforward}.
     *
     * @param speedMPerS     current or commanded translational speed in m/s
     * @param curvature      signed curvature {@code kappa(t^*)} in {@code rad/m}
     * @param unitNormalLeft left unit normal {@code N(t^*)} at {@code t^*}
     * @param kCentripetal   centripetal feedforward gain
     * @param outFeedforward pre-allocated destination vector in field NWU coordinates
     */
    public void computeCentripetalFeedforwardInto(
            double speedMPerS,
            double curvature,
            Vec2d unitNormalLeft,
            double kCentripetal,
            Vec2d outFeedforward) {
        double mag = kCentripetal * speedMPerS * speedMPerS * curvature;
        outFeedforward.x = mag * unitNormalLeft.x;
        outFeedforward.y = mag * unitNormalLeft.y;
    }
}
