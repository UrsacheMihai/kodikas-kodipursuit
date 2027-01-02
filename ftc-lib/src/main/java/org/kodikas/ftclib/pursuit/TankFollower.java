package org.kodikas.ftclib.pursuit;

import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.MathUtil;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/**
 * Follows a path with a robot that cannot move sideways, such as a tank drive.
 *
 * <p><b>Steering.</b> {@link GuidedVectorField} says in which direction the robot should drive: along the
 * path when it is on it, and towards the path when it is beside it. The robot turns to that direction:</p>
 * <pre>
 * omega = turn of the path + turn of the field + kPHeading * heading error - kDHeading * (measured - expected turn)
 * </pre>
 *
 * <p><b>Speed.</b> {@link VelocityEnvelope} gives the highest safe speed for the bends and the end of the
 * path. The more the robot looks away from the wanted direction, the slower it drives. From 60° on it
 * turns on the spot.</p>
 *
 * <p><b>End.</b> The robot stops beside the end point at the latest, looking along the path. A distance
 * that is left to the side stays, because the robot cannot move that way.
 * {@link #getDistanceToEndM()} tells how far away the end point is.</p>
 *
 * <p>Uses {@code maxVelMPerS}, {@code maxAccelMPerS2}, {@code maxDecelMPerS2},
 * {@code maxLateralAccelMPerS2}, {@code kGvf}, {@code kPHeading}, {@code kDHeading},
 * {@code maxOmegaRadPerSec}, {@code terminalCaptureRadiusM}, {@code kPTerminalPosX}, both tolerances, the settle values and the smallest
 * speeds of {@link PathConstraints}. Following a path allocates {@code 0 bytes/tick}.</p>
 */
public final class TankFollower {
    private static final double DEFAULT_FLY_BY_RADIUS_M = 0.085;
    private static final double DEFAULT_END_TIMEOUT_SEC = 1.25;
    /** Motors follow their power about this late, so braking and curves begin earlier. */
    private static final double MOTOR_LEAD_SEC = 0.112;
    private static final double COS_TURN_ON_THE_SPOT = 0.5;
    private static final double MIN_PATH_SCALE = 0.2;
    private static final double MAX_SETTLE_OMEGA_RAD_PER_SEC = 0.15;
    private static final double MAX_BACK_UP_SPEED_M_PER_S = 0.30;
    /** The help for a turn that friction holds reaches its largest value after a third of a second. */
    private static final double FRICTION_HELP_GROWTH_PER_SEC = 3.0;
    private static final double MAX_FRICTION_HELP = 0.5;
    /** From this many times the breakaway speed on, the robot turns without help. */
    private static final double TURNS_WELL = 4.0;
    private static final double TURN_RATE_SMOOTHING_SEC = 0.1;
    private static final double TURN_NEARLY_DONE_RAD = Math.toRadians(10.0);
    private static final double CORNER_NEEDS_STOP_COS = Math.cos(Math.toRadians(30.0));

    private final GuidedVectorField field = new GuidedVectorField();
    private final VelocityEnvelope envelope = new VelocityEnvelope();
    private final Vec2d position = new Vec2d();
    private final Vec2d tangent = new Vec2d();
    private final Vec2d direction = new Vec2d();
    private final Vec2d endPoint = new Vec2d();
    private final PathConstraints turnLimits = new PathConstraints();

    private KodiPathChain chain;
    private int segmentIndex;
    private double t;
    private double speed;
    private double lastHeading;
    private double turnRate;
    /** How long friction has held the turn. */
    private double heldSec;
    private boolean heldLeft;
    private double flyByRadiusM = DEFAULT_FLY_BY_RADIUS_M;
    private double endTimeoutSec = DEFAULT_END_TIMEOUT_SEC;
    private boolean ending;
    private double endingSec;
    private double settledSec;
    private double headingErrorRad;
    private double distanceToEndM;
    private double turnGoalRad;
    private boolean turning;
    private boolean active;
    private int run;

    /** Creates a follower that stands still until {@link #start(KodiPathChain)} or {@link #startTurn(double, PathConstraints)}. */
    public TankFollower() {
    }

    /**
     * Checks that a tank drive can follow the path. It can only look along the path or backwards. Call this
     * in {@code onInit()} to find a mistake before the match.
     *
     * @param path path to check
     * @throws IllegalArgumentException if a segment asks for another heading
     */
    public static void requireDrivable(KodiPathChain path) {
        for (int i = 0; i < path.size(); i++) {
            HeadingController.HeadingMode mode = path.getSegment(i).headingMode;
            if (mode != HeadingController.HeadingMode.TANGENT && mode != HeadingController.HeadingMode.BACKWARDS) {
                throw new IllegalArgumentException("Segment " + (i + 1) + " asks for the heading " + mode
                        + ". A tank drive can only look along the path or backwards. Use startTurn to turn on the spot.");
            }
        }
    }

    /**
     * Starts a path from its beginning. An empty path is finished at once.
     *
     * @param path path to follow
     * @throws IllegalArgumentException if a segment asks for a heading a tank drive cannot keep
     */
    public void start(KodiPathChain path) {
        cancel();
        if (path == null || path.size() == 0) {
            return;
        }
        requireDrivable(path);
        for (int i = 0; i < path.size(); i++) {
            path.getSegment(i).resetTriggers();
        }
        chain = path;
        segmentIndex = 0;
        t = 0.0;
        distanceToEndM = Double.NaN;
        active = true;
    }

    /**
     * Turns on the spot, the short way round.
     *
     * @param headingRad heading on the field at the end, in radians
     * @param limits     turning speed, tolerance and tuning values; they are copied
     */
    public void startTurn(double headingRad, PathConstraints limits) {
        cancel();
        if (Double.isNaN(headingRad) || Double.isInfinite(headingRad)) {
            throw new IllegalArgumentException("The heading is not a number: " + headingRad);
        }
        turnLimits.copyFrom(limits);
        turnGoalRad = headingRad;
        turning = true;
        active = true;
    }

    /** Ends the path or the turn. The next {@link #update} gives a speed of zero. */
    public void cancel() {
        run++;
        if (chain != null && segmentIndex < chain.size()) {
            chain.getSegment(segmentIndex).stopTriggers();
        }
        active = false;
        turning = false;
        chain = null;
        speed = 0.0;
        lastHeading = Double.NaN;
        turnRate = 0.0;
        heldSec = 0.0;
        headingErrorRad = 0.0;
        distanceToEndM = 0.0;
        forgetEnding();
    }

    private void forgetEnding() {
        ending = false;
        endingSec = 0.0;
        settledSec = 0.0;
    }

    /**
     * Sets how close to its end a segment with an end speed is left for the next one.
     *
     * @param radiusMeters distance in meters, at least 0.01
     */
    public void setFlyByRadiusMeters(double radiusMeters) {
        if (Double.isFinite(radiusMeters)) {
            flyByRadiusM = Math.max(0.01, radiusMeters);
        }
    }

    /**
     * Sets how long the robot may correct at the end of a segment or a turn before it goes on anyway. A robot
     * that is blocked while it turns there gives up after the same time. In the middle of a path there is no
     * such limit, so give the command a time limit of its own.
     *
     * @param seconds time in seconds, at least 0.1
     */
    public void setEndTimeoutSec(double seconds) {
        if (seconds > Double.NEGATIVE_INFINITY) {
            endTimeoutSec = Math.max(0.10, seconds);
        }
    }

    /**
     * Works out the next robot speed. Call it once per loop.
     *
     * @param pose           position on the field
     * @param measuredSpeeds measured robot speed, or {@code null} if it is not known
     * @param dtSeconds      time since the last loop in seconds
     * @param scheduler      runs the events of the path, or {@code null} to run them at once
     * @param outRobotSpeeds receives the speed; {@code vy} is always 0
     */
    public void update(Pose2d pose, ChassisSpeeds measuredSpeeds, double dtSeconds,
            KodiScheduler scheduler, ChassisSpeeds outRobotSpeeds) {
        outRobotSpeeds.clear();
        if (!active) {
            return;
        }
        if (!isNumber(pose.x + pose.y + pose.heading)) {
            speed = 0.0;
            return;
        }
        double dt = isNumber(dtSeconds) ? Math.max(0.0, dtSeconds) : 0.0;
        double measuredOmega = measuredSpeeds != null && isNumber(measuredSpeeds.omega)
                ? measuredSpeeds.omega : Double.NaN;
        double measuredForward = measuredSpeeds != null && isNumber(measuredSpeeds.vx)
                ? measuredSpeeds.vx : Double.NaN;
        // Without a measured speed, the position still shows whether the robot turns at all.
        if (!Double.isNaN(measuredOmega)) {
            turnRate = measuredOmega;
        } else if (dt > 0.0) {
            // Averaged over a few loops, or a heading that shakes a little would look like turning.
            double now = Double.isNaN(lastHeading) ? 0.0 : MathUtil.angleDiffRad(pose.heading, lastHeading) / dt;
            turnRate += (now - turnRate) * dt / (dt + TURN_RATE_SMOOTHING_SEC);
        }
        lastHeading = pose.heading;
        if (turning) {
            outRobotSpeeds.omega = turnOnTheSpot(pose, measuredOmega, dt);
        } else {
            followPath(pose, measuredForward, measuredOmega, dt, scheduler, outRobotSpeeds);
        }
    }

    private double turnOnTheSpot(Pose2d pose, double measuredOmega, double dt) {
        headingErrorRad = MathUtil.angleDiffRad(turnGoalRad, pose.heading);
        boolean nearlyDone = Math.abs(headingErrorRad) <= TURN_NEARLY_DONE_RAD;
        boolean settled = Math.abs(headingErrorRad) <= turnLimits.headingToleranceRad
                && Math.abs(turnRate) <= MAX_SETTLE_OMEGA_RAD_PER_SEC;
        if (endIsReached(settled, nearlyDone, turnLimits, dt)) {
            cancel();
            return 0.0;
        }
        return steer(headingErrorRad, 0.0, measuredOmega, true, turnLimits, dt);
    }

    private void followPath(Pose2d pose, double measuredForward, double measuredOmega, double dt,
            KodiScheduler scheduler, ChassisSpeeds out) {
        // An event of the path may cancel it or start another one. Then this loop has nothing more to say.
        int thisRun = run;
        pose.positionInto(position);
        KodiPathSegment segment = chain.getSegment(segmentIndex);
        double endSpeed = endSpeed();
        double left = locate(segment, scheduler);
        if (run != thisRun) {
            return;
        }
        if (endSpeed > MathUtil.EPSILON && (t >= 0.99 || left <= flyByRadiusM)) {
            if (!nextSegment(segment, scheduler)) {
                return;
            }
            segment = chain.getSegment(segmentIndex);
            endSpeed = endSpeed();
            left = locate(segment, scheduler);
            if (run != thisRun) {
                return;
            }
        }
        PathConstraints limits = segment.constraints;
        boolean drivesThrough = endSpeed > MathUtil.EPSILON;
        // Everything below looks in the direction of travel. Driving backwards, that is the back of the robot.
        double side = segment.headingMode == HeadingController.HeadingMode.BACKWARDS ? -1.0 : 1.0;
        double travelHeading = side > 0.0 ? pose.heading : pose.heading + Math.PI;

        double toEndX = endPoint.x - position.x;
        double toEndY = endPoint.y - position.y;
        double endRadius = Math.max(limits.positionToleranceM, limits.terminalCaptureRadiusM);
        ending = !drivesThrough && (ending || left <= endRadius);

        double wantedTurn;
        double wantedSpeed;
        double along = 0.0;
        if (ending) {
            // The end is a line across the path. The robot stops on it and looks along the path.
            segment.curve.unitTangentInto(1.0, tangent);
            along = toEndX * tangent.x + toEndY * tangent.y;
            double beside = toEndY * tangent.x - toEndX * tangent.y;
            double stopZone = 0.5 * limits.positionToleranceM;
            double correction = Math.atan(limits.kGvf * beside)
                    * MathUtil.clamp((along - stopZone) / Math.max(endRadius, MathUtil.EPSILON), 0.0, 1.0);
            headingErrorRad = MathUtil.angleDiffRad(
                    Math.atan2(tangent.y, tangent.x) + correction, travelHeading);
            wantedTurn = 0.0;
            wantedSpeed = along > 0.0
                    ? Math.min(Math.min(brakingSpeed(along, limits), limits.kPTerminalPosX * along), limits.maxVelMPerS)
                    : Math.max(limits.kPTerminalPosX * along, -Math.min(MAX_BACK_UP_SPEED_M_PER_S, limits.maxVelMPerS));
            if (Math.abs(along) <= limits.positionToleranceM) {
                wantedSpeed = Math.abs(along) <= stopZone ? 0.0 : wantedSpeed;
            } else if (Math.abs(wantedSpeed) < limits.minTranslationalSpeedMPerS) {
                wantedSpeed = Math.copySign(Math.min(limits.minTranslationalSpeedMPerS, limits.maxVelMPerS), along);
            }
            wantedSpeed *= speedShare(headingErrorRad);
            // Braking is never delayed. Only getting faster, also in the other direction, takes its time.
            double before = speed * wantedSpeed > 0.0 ? Math.abs(speed) : 0.0;
            wantedSpeed = Math.copySign(
                    Math.min(Math.abs(wantedSpeed), before + limits.maxAccelMPerS2 * dt), wantedSpeed);
            speed = wantedSpeed;
        } else {
            field.computeInto(segment.curve, t, position, limits.kGvf, direction);
            field.getLastUnitTangentInto(tangent);
            headingErrorRad = MathUtil.angleDiffRad(Math.atan2(direction.y, direction.x), travelHeading);
            double curvature = segment.curve.curvature(t);
            double limit = envelope.computeTargetSpeed(
                    segment.curve, segment.arcLengthTable, t, limits, endSpeed, true);
            if (!drivesThrough) {
                limit = Math.min(limit, brakingSpeed(left, limits));
            }

            limit = Math.max(limit, Math.min(limits.minTranslationalSpeedMPerS, limits.maxVelMPerS));
            limit *= speedShare(headingErrorRad);
            speed = Math.min(limit, Math.max(0.0, speed) + limits.maxAccelMPerS2 * dt);
            wantedSpeed = speed;

            // How fast the wanted direction itself turns while the robot drives.
            double offset = field.getLastSignedCrossTrackError();
            double angle = MathUtil.angleDiffRad(travelHeading, Math.atan2(tangent.y, tangent.x));
            double alongPath = speed * Math.cos(angle) / Math.max(MIN_PATH_SCALE, 1.0 - curvature * offset);
            double scaled = limits.kGvf * offset;
            double soon = segment.arcLengthTable.totalLength() - left + alongPath * MOTOR_LEAD_SEC;
            wantedTurn = segment.arcLengthTable.curvatureAtS(soon) * alongPath
                    - limits.kGvf * speed * Math.sin(angle) / (1.0 + scaled * scaled);
        }

        if (ending) {
            boolean settled = Math.abs(along) <= limits.positionToleranceM
                    && Math.abs(headingErrorRad) <= limits.headingToleranceRad
                    && !(Math.abs(measuredForward) > limits.settleVelocityMPerS)
                    && Math.abs(turnRate) <= MAX_SETTLE_OMEGA_RAD_PER_SEC;
            if (endIsReached(settled, speedShare(headingErrorRad) > 0.0, limits, dt)) {
                nextSegment(segment, scheduler);
                return;
            }
        }
        boolean hardlyDrives = Math.abs(wantedSpeed) <= limits.minTranslationalSpeedMPerS;
        out.set(side * wantedSpeed, 0.0,
                steer(headingErrorRad, wantedTurn, measuredOmega, hardlyDrives, limits, dt));
    }

    /** Finds the closest point of the path and runs the events up to it. Returns the meters that are left. */
    private double locate(KodiPathSegment segment, KodiScheduler scheduler) {
        t = segment.arcLengthTable.project(segment.curve, position, t);
        double left = Math.max(0.0, segment.arcLengthTable.totalLength() - segment.arcLengthTable.sAtT(t));
        segment.curve.evalInto(1.0, endPoint);
        distanceToEndM = Math.hypot(endPoint.x - position.x, endPoint.y - position.y);
        segment.evaluateTriggers(t, left, scheduler);
        return left;
    }

    /** Goes on to the next segment. Returns false when there is none and the path is finished. */
    private boolean nextSegment(KodiPathSegment done, KodiScheduler scheduler) {
        int thisRun = run;
        done.evaluateTriggers(1.0, 0.0, scheduler);
        if (run != thisRun) {
            return false;
        }
        if (segmentIndex + 1 >= chain.size()) {
            double missed = distanceToEndM;
            cancel();
            distanceToEndM = missed;
            return false;
        }
        segmentIndex++;
        t = 0.0;
        speed = ending ? 0.0 : speed;
        forgetEnding();
        return true;
    }

    /** The robot must stop before it changes between forward and backwards, and at a sharp corner. */
    private double endSpeed() {
        KodiPathSegment segment = chain.getSegment(segmentIndex);
        if (segmentIndex + 1 < chain.size()) {
            KodiPathSegment next = chain.getSegment(segmentIndex + 1);
            segment.curve.unitTangentInto(1.0, tangent);
            next.curve.unitTangentInto(0.0, direction);
            if (segment.headingMode != next.headingMode
                    || tangent.x * direction.x + tangent.y * direction.y < CORNER_NEEDS_STOP_COS) {
                return 0.0;
            }
        }
        return segment.endVelocityMPerS;
    }

    /** A long turn does not use up the time for correcting, as long as the robot really turns. */
    private boolean endIsReached(boolean settled, boolean correcting, PathConstraints limits, double dt) {
        if (correcting || Math.abs(turnRate) <= MAX_SETTLE_OMEGA_RAD_PER_SEC) {
            endingSec += dt;
        }
        settledSec = settled ? settledSec + dt : 0.0;
        return settledSec >= Math.max(limits.settleDwellSec, MathUtil.EPSILON) || endingSec >= endTimeoutSec;
    }

    private double steer(double error, double expected, double measured, boolean hardlyDrives,
            PathConstraints limits, double dt) {
        double omega = limits.kPHeading * error + expected;
        if (!Double.isNaN(measured)) {
            omega -= limits.kDHeading * (measured - expected);
        }
        // Nobody knows how much power this floor needs. So the help grows until the robot turns, stays while it
        // turns slowly, and gets smaller when it turns well.
        double still = limits.turnStictionBreakawayOmegaRadPerSec;
        double rate = Math.abs(turnRate);
        double least = limits.minTurnStictionOmegaRadPerSec;
        boolean needed = least > 0.0 && Math.abs(error) > limits.headingToleranceRad
                && Math.abs(expected) < 0.05 && omega * error >= 0.0;
        if (needed && heldLeft != error > 0.0) {
            heldLeft = error > 0.0;
            heldSec = 0.0;
        }
        if (needed && rate < TURNS_WELL * still) {
            double most = Math.max(least, MAX_FRICTION_HELP * limits.maxOmegaRadPerSec);
            double fade = MathUtil.clamp((TURNS_WELL * still - rate) / ((TURNS_WELL - 1.0) * still), 0.0, 1.0);
            double help = (rate < still ? least : 0.0)
                    + fade * (most - least) * FRICTION_HELP_GROWTH_PER_SEC * heldSec;
            if (Math.abs(omega) < help) {
                omega = Math.copySign(help, error);
            }
        }
        if (!hardlyDrives) {
            heldSec = 0.0;
        } else if (needed && rate < still) {
            heldSec = Math.min(heldSec + dt, 1.0 / FRICTION_HELP_GROWTH_PER_SEC);
        } else if (rate >= TURNS_WELL * still) {
            heldSec = Math.max(0.0, heldSec - dt);
        }
        return MathUtil.clamp(omega, -limits.maxOmegaRadPerSec, limits.maxOmegaRadPerSec);
    }

    /** 1 when the robot looks the right way, 0 from 60 degrees on. */
    private static double speedShare(double error) {
        return Math.max(0.0, (Math.cos(error) - COS_TURN_ON_THE_SPOT) / (1.0 - COS_TURN_ON_THE_SPOT));
    }

    /** The speed from which the robot can still stop in time, although the motors react a little late. */
    private static double brakingSpeed(double meters, PathConstraints limits) {
        double decel = Math.max(limits.maxDecelMPerS2, 1.0e-3);
        double late = decel * MOTOR_LEAD_SEC;
        return Math.max(0.0, Math.sqrt(late * late + 2.0 * decel * Math.max(0.0, meters)) - late);
    }

    private static boolean isNumber(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    /**
     * Tells whether a path or a turn is running.
     *
     * @return true from the start until the end or {@link #cancel()}
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Tells whether there is nothing left to do. This does not say that the robot stands exactly at the
     * end, see {@link #getDistanceToEndM()}.
     *
     * @return true when no path and no turn is running
     */
    public boolean isFinished() {
        return !active;
    }

    /**
     * Returns the number of the segment the robot is on.
     *
     * @return index from 0
     */
    public int getCurrentSegmentIndex() {
        return segmentIndex;
    }

    /**
     * Returns how far the robot is beside the path.
     *
     * @return distance in meters, positive when the robot is to the left of the path
     */
    public double getLastSignedCrossTrackError() {
        return field.getLastSignedCrossTrackError();
    }

    /**
     * Returns how far the robot still has to turn to look the right way.
     *
     * @return angle in radians, positive to the left
     */
    public double getLastHeadingErrorRad() {
        return headingErrorRad;
    }

    /**
     * Returns the straight distance to the end of the current segment. After the path it tells how far
     * from the end point the robot stopped, because a tank drive cannot correct to the side.
     *
     * @return distance in meters, or not a number before the first {@link #update} of a path
     */
    public double getDistanceToEndM() {
        return distanceToEndM;
    }
}
