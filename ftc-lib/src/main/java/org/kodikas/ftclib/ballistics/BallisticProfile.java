package org.kodikas.ftclib.ballistics;

import org.kodikas.ftclib.math.MathUtil;

/**
 * Zero-allocation empirical ballistic lookup profile mapping horizontal launch distance
 * to hood servo pitch, projectile time-of-flight, and 2-stage flywheel power/RPM.
 *
 * <p>Uses Fritsch-Carlson monotonic piecewise-cubic Hermite interpolation (PCHIP)
 * across pre-allocated empirical calibration knots (typically 4 distances) so that
 * interpolated hood angles and time-of-flight curves are \(C^1\)-continuous and
 * guaranteed free of Runge oscillations or non-monotonic overshoot.</p>
 *
 * <p>Enforces configurable normalized mechanical safety clamps (defaulting to
 * {@code [0.05, 0.95]} and adjustable within {@code [0.0, 1.0]} via
 * {@link #setHoodSafetyClamps(double, double)}, e.g., {@code [0.02, 0.98]} when driven by an
 * external servo power injector) on hood servo commands to prevent sector-gear slip at
 * mechanical limits, and implements a 2-stage automatic flywheel speed controller (warm idle
 * {@code 0.55} when empty and idle, instant scoring boost when intaking or holding \(\ge 1\)
 * game piece).</p>
 *
 * <p>For a non-finite distance, the lookup functions return the configured minimum hood
 * pitch, {@link #MIN_TOF_SECONDS}, and zero scoring power.</p>
 */
public final class BallisticProfile {

    /** Strict lower software safety clamp (+5% from 0.0) preventing hood gear slip. */
    public static final double HOOD_MIN_SAFE_NORMALIZED = 0.05;

    /** Strict upper software safety clamp (-5% from 1.0) preventing hood gear slip. */
    public static final double HOOD_MAX_SAFE_NORMALIZED = 0.95;

    /** Default warm-idle normalized flywheel power when empty and intake is inactive. */
    public static final double DEFAULT_WARM_IDLE_POWER = 0.55;

    /** Default free-speed nominal RPM for tandem 1:1 shooter motors. */
    public static final double DEFAULT_MAX_FLYWHEEL_RPM = 6000.0;

    /** Minimum physical time-of-flight floor in seconds to prevent division-by-zero. */
    public static final double MIN_TOF_SECONDS = 0.02;

    /** Maximum supported empirical calibration knots in the pre-allocated table. */
    public static final int MAX_KNOTS = 16;

    private final double[] distancesMeters;
    private final double[] rawHoodPitches;
    private final double[] hoodPitches;
    private final double[] tofSeconds;
    private final double[] scoringPowers;

    private final double[] hoodTangents;
    private final double[] tofTangents;
    private final double[] powerTangents;

    private int knotCount;
    private double warmIdlePower;
    private double maxFlywheelRpm;
    private double hoodMinClamp;
    private double hoodMaxClamp;

    /**
     * Constructs a ballistic profile from empirical knot arrays using default warm-idle power (0.55)
     * and default max flywheel RPM (6000.0).
     *
     * @param distancesMeters strictly increasing horizontal distances in meters (minimum 2, typically 4)
     * @param hoodPitches     normalized hood servo setpoints at each distance knot
     * @param tofSeconds      measured projectile times-of-flight in seconds at each distance knot
     * @param scoringPowers   normalized scoring flywheel powers in [0.0, 1.0] at each distance knot
     */
    public BallisticProfile(
            double[] distancesMeters,
            double[] hoodPitches,
            double[] tofSeconds,
            double[] scoringPowers) {
        this(
                distancesMeters,
                hoodPitches,
                tofSeconds,
                scoringPowers,
                DEFAULT_WARM_IDLE_POWER,
                DEFAULT_MAX_FLYWHEEL_RPM);
    }

    /**
     * Constructs a fully parameterized ballistic profile with pre-allocated PCHIP tangent tables.
     *
     * @param distancesMeters strictly increasing horizontal distances in meters
     * @param hoodPitches     normalized hood servo setpoints at each distance knot
     * @param tofSeconds      measured projectile times-of-flight in seconds at each distance knot
     * @param scoringPowers   normalized scoring flywheel powers in [0.0, 1.0] at each distance knot
     * @param warmIdlePower   normalized warm-idle flywheel power when empty and not intaking
     * @param maxFlywheelRpm  nominal free-speed RPM corresponding to 1.0 normalized power
     */
    public BallisticProfile(
            double[] distancesMeters,
            double[] hoodPitches,
            double[] tofSeconds,
            double[] scoringPowers,
            double warmIdlePower,
            double maxFlywheelRpm) {
        this.distancesMeters = new double[MAX_KNOTS];
        this.rawHoodPitches = new double[MAX_KNOTS];
        this.hoodPitches = new double[MAX_KNOTS];
        this.tofSeconds = new double[MAX_KNOTS];
        this.scoringPowers = new double[MAX_KNOTS];

        this.hoodTangents = new double[MAX_KNOTS];
        this.tofTangents = new double[MAX_KNOTS];
        this.powerTangents = new double[MAX_KNOTS];

        this.hoodMinClamp = HOOD_MIN_SAFE_NORMALIZED;
        this.hoodMaxClamp = HOOD_MAX_SAFE_NORMALIZED;
        this.warmIdlePower = DEFAULT_WARM_IDLE_POWER;
        this.maxFlywheelRpm = DEFAULT_MAX_FLYWHEEL_RPM;
        setWarmIdlePower(warmIdlePower);
        setMaxFlywheelRpm(maxFlywheelRpm);

        updateTable(distancesMeters, hoodPitches, tofSeconds, scoringPowers);
    }

    /**
     * Creates a generic, season-agnostic default 4-point empirical ballistic profile covering
     * {@code 0.90 m} to {@code 3.35 m}.
     *
     * <p>Callers with robot-specific empirical calibration knots or safety clamps should construct
     * their own {@link BallisticProfile} instance rather than relying on these generic baseline
     * defaults.</p>
     *
     * @return pre-configured generic 4-point {@link BallisticProfile}
     */
    public static BallisticProfile createDefault() {
        double[] defaultDistances = new double[] {0.90, 1.65, 2.45, 3.35};
        double[] defaultHoodPitches = new double[] {0.16, 0.40, 0.66, 0.88};
        double[] defaultTofSeconds = new double[] {0.19, 0.33, 0.49, 0.66};
        double[] defaultScoringPowers = new double[] {0.76, 0.82, 0.88, 0.94};
        return new BallisticProfile(
                defaultDistances,
                defaultHoodPitches,
                defaultTofSeconds,
                defaultScoringPowers,
                DEFAULT_WARM_IDLE_POWER,
                DEFAULT_MAX_FLYWHEEL_RPM);
    }

    /**
     * Updates the empirical calibration table in-place with zero heap allocations and recomputes
     * monotonic cubic Hermite tangents.
     *
     * @param distances strictly increasing horizontal distances in meters
     * @param pitches   normalized hood servo setpoints at each knot
     * @param tofs      projectile times-of-flight in seconds at each knot
     * @param powers    normalized scoring flywheel powers at each knot
     */
    public void updateTable(
            double[] distances,
            double[] pitches,
            double[] tofs,
            double[] powers) {
        if (distances == null || pitches == null || tofs == null || powers == null) {
            throw new IllegalArgumentException("Ballistic table arrays must not be null");
        }
        int n = distances.length;
        if (pitches.length != n || tofs.length != n || powers.length != n) {
            throw new IllegalArgumentException("Every column of the shot table needs the same number of rows");
        }
        if (n < 2 || n > MAX_KNOTS) {
            throw new IllegalArgumentException("Knot count must be in [2, " + MAX_KNOTS + "], got " + n);
        }
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(distances[i]) || (i > 0 && distances[i] <= distances[i - 1])) {
                throw new IllegalArgumentException("Distances must be strictly increasing");
            }
            if (!Double.isFinite(pitches[i]) || !Double.isFinite(tofs[i]) || !Double.isFinite(powers[i])) {
                throw new IllegalArgumentException("Row " + (i + 1) + " of the shot table has a value that is not a number");
            }
        }
        for (int i = 0; i < n; i++) {
            this.distancesMeters[i] = distances[i];
            this.rawHoodPitches[i] = pitches[i];
            this.hoodPitches[i] = MathUtil.clamp(pitches[i], hoodMinClamp, hoodMaxClamp);
            this.tofSeconds[i] = Math.max(MIN_TOF_SECONDS, tofs[i]);
            this.scoringPowers[i] = MathUtil.clamp(powers[i], 0.0, 1.0);
        }
        this.knotCount = n;

        MathUtil.computeMonotonicCubicTangents(this.distancesMeters, this.hoodPitches, n, this.hoodTangents);
        MathUtil.computeMonotonicCubicTangents(this.distancesMeters, this.tofSeconds, n, this.tofTangents);
        MathUtil.computeMonotonicCubicTangents(this.distancesMeters, this.scoringPowers, n, this.powerTangents);
    }

    /**
     * Evaluates the monotonic piecewise-cubic interpolated hood pitch \(\phi_{\text{hood}}(d)\),
     * strictly clamped to the active hood safety bounds {@code [hoodMinClamp, hoodMaxClamp]}
     * (default {@code [0.05, 0.95]}).
     *
     * <p>Allocation guarantee: {@code 0 bytes}.</p>
     *
     * @param distanceMeters horizontal distance to virtual target in meters
     * @return clamped normalized hood servo setpoint in {@code [hoodMinClamp, hoodMaxClamp]}
     */
    public double evaluateHoodPitch(double distanceMeters) {
        if (!Double.isFinite(distanceMeters)) {
            return hoodMinClamp;
        }
        double rawPitch = MathUtil.interpolateMonotonicCubic(
                distanceMeters, distancesMeters, hoodPitches, hoodTangents, knotCount);
        return MathUtil.clamp(rawPitch, hoodMinClamp, hoodMaxClamp);
    }

    /**
     * Evaluates the monotonic piecewise-cubic interpolated projectile time-of-flight \(T_{\text{of}}(d)\).
     *
     * <p>For distances outside the calibrated knot domain {@code [d_min, d_max]}, smoothly clamps
     * to the calibrated boundary knots via {@link MathUtil#interpolateMonotonicCubic} while remaining
     * strictly positive (\(\ge 0.02\text{ s}\)).</p>
     *
     * <p>Allocation guarantee: {@code 0 bytes}.</p>
     *
     * @param distanceMeters horizontal distance to virtual target in meters
     * @return projectile time-of-flight in seconds
     */
    public double evaluateTimeOfFlight(double distanceMeters) {
        if (!Double.isFinite(distanceMeters)) {
            return MIN_TOF_SECONDS;
        }
        if (knotCount > 0 && distanceMeters < distancesMeters[0]) {
            double d0 = Math.max(1.0e-3, distancesMeters[0]);
            double scaled = tofSeconds[0] * (Math.max(0.0, distanceMeters) / d0);
            return Math.max(MIN_TOF_SECONDS, scaled);
        }
        double tof = MathUtil.interpolateMonotonicCubic(
                distanceMeters, distancesMeters, tofSeconds, tofTangents, knotCount);
        return Math.max(MIN_TOF_SECONDS, tof);
    }

    /**
     * Evaluates the monotonic piecewise-cubic interpolated scoring flywheel power \(u_{\text{score}}(d)\).
     *
     * <p>Allocation guarantee: {@code 0 bytes}.</p>
     *
     * @param distanceMeters horizontal distance to virtual target in meters
     * @return scoring flywheel power in {@code [0.0, 1.0]}
     */
    public double evaluateScoringPower(double distanceMeters) {
        if (!Double.isFinite(distanceMeters)) {
            return 0.0;
        }
        double rawPower = MathUtil.interpolateMonotonicCubic(
                distanceMeters, distancesMeters, scoringPowers, powerTangents, knotCount);
        return MathUtil.clamp(rawPower, 0.0, 1.0);
    }

    /**
     * Computes target flywheel normalized power according to the 2-stage automatic speed profile:
     * <ul>
     *   <li>Warm Idle ({@code 0.55}) when empty ({@code gamePieceCount <= 0}) and {@code !intakeActive}.</li>
     *   <li>Scoring Boost (\(u_{\text{score}}(d)\)) immediately when {@code intakeActive} is true or
     *       {@code gamePieceCount >= 1}, eliminating spin-up latency when firing is requested.</li>
     * </ul>
     *
     * <p>Allocation guarantee: {@code 0 bytes}.</p>
     *
     * @param distanceMeters horizontal distance to virtual target in meters
     * @param gamePieceCount current number of game pieces held in the transfer path
     * @param intakeActive   true if the intake mechanism is actively collecting
     * @return target normalized flywheel power in {@code [0.0, 1.0]}
     */
    public double computeTargetFlywheelPower(
            double distanceMeters,
            int gamePieceCount,
            boolean intakeActive) {
        if (gamePieceCount <= 0 && !intakeActive) {
            return warmIdlePower;
        }
        return evaluateScoringPower(distanceMeters);
    }

    /**
     * Computes target nominal flywheel RPM for the current distance and 2-stage state.
     *
     * <p>Allocation guarantee: {@code 0 bytes}.</p>
     *
     * @param distanceMeters horizontal distance to virtual target in meters
     * @param gamePieceCount current number of game pieces held
     * @param intakeActive   true if the intake mechanism is actively collecting
     * @return target nominal flywheel speed in RPM
     */
    public double computeTargetFlywheelRpm(
            double distanceMeters,
            int gamePieceCount,
            boolean intakeActive) {
        return computeTargetFlywheelPower(distanceMeters, gamePieceCount, intakeActive) * maxFlywheelRpm;
    }

    /**
     * Configures custom hood software clamps within the full normalized servo domain
     * {@code [0.0, 1.0]} (e.g., {@code [0.02, 0.98]} for {@code 540-2460 us} over {@code 500-2500 us}).
     *
     * @param minNormalized requested lower clamp (clamped to {@code [0.0, 1.0]})
     * @param maxNormalized requested upper clamp (clamped to {@code [safeMin, 1.0]})
     */
    public void setHoodSafetyClamps(double minNormalized, double maxNormalized) {
        if (!Double.isFinite(minNormalized) || !Double.isFinite(maxNormalized)) {
            return;
        }
        double safeMin = MathUtil.clamp(minNormalized, 0.0, 1.0);
        double safeMax = MathUtil.clamp(maxNormalized, safeMin, 1.0);
        this.hoodMinClamp = safeMin;
        this.hoodMaxClamp = safeMax;
        for (int i = 0; i < knotCount; i++) {
            this.hoodPitches[i] = MathUtil.clamp(this.rawHoodPitches[i], hoodMinClamp, hoodMaxClamp);
        }
        MathUtil.computeMonotonicCubicTangents(this.distancesMeters, this.hoodPitches, knotCount, this.hoodTangents);
    }

    /** Returns the flywheel power used while the robot waits without a game piece, from 0 to 1. */
    public double getWarmIdlePower() {
        return warmIdlePower;
    }

    /**
     * Sets the flywheel power used while the robot waits without a game piece. It is limited to 0
     * to 1.
     */
    public void setWarmIdlePower(double warmIdlePower) {
        if (Double.isFinite(warmIdlePower)) {
            this.warmIdlePower = MathUtil.clamp(warmIdlePower, 0.0, 1.0);
        }
    }

    /** Returns the flywheel speed in revolutions per minute that counts as power 1.0. */
    public double getMaxFlywheelRpm() {
        return maxFlywheelRpm;
    }

    /**
     * Sets the flywheel speed in revolutions per minute that counts as power 1.0. The smallest
     * value is 1.
     */
    public void setMaxFlywheelRpm(double maxFlywheelRpm) {
        if (Double.isFinite(maxFlywheelRpm)) {
            this.maxFlywheelRpm = Math.max(1.0, maxFlywheelRpm);
        }
    }

    /** Returns how many rows the shot table has. */
    public int getKnotCount() {
        return knotCount;
    }

    /** Returns the lowest hood position this table may give, from 0 to 1. */
    public double getHoodMinClamp() {
        return hoodMinClamp;
    }

    /** Returns the highest hood position this table may give, from 0 to 1. */
    public double getHoodMaxClamp() {
        return hoodMaxClamp;
    }

    /** Returns the distance of one table row in meters. Row 0 is the closest. */
    public double getDistanceKnot(int index) {
        return distancesMeters[index];
    }

    /**
     * Returns the hood position of one table row after the hood limits were applied. Row 0 is the
     * closest.
     */
    public double getHoodPitchKnot(int index) {
        return hoodPitches[index];
    }

    /** Returns the flight time of one table row in seconds. Row 0 is the closest. */
    public double getTofKnot(int index) {
        return tofSeconds[index];
    }

    /** Returns the flywheel power of one table row, from 0 to 1. Row 0 is the closest. */
    public double getScoringPowerKnot(int index) {
        return scoringPowers[index];
    }
}
