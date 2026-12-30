package org.kodikas.ftclib.calibration;

/**
 * Finds where a tilted camera sits on a robot from pictures of fixed fiducial tags, taken from
 * several known robot poses.
 *
 * <p>One least-squares fit solves eight unknowns together: camera forward, left and height, tilt
 * (plus = up), yaw (plus = left), a common shift of all tags on the field, and the distance scale of
 * the camera. The tag directions carry most of the weight, because a camera measures directions much
 * better than distances. Poses that look at the tags from opposite sides are needed to tell the
 * camera position from the tag shift.</p>
 *
 * <p>Camera space: x right, y down, z forward. Robot space: x forward, y left, z up. Meters and
 * radians. Camera roll is not modeled.</p>
 */
public final class CameraMountSolver {

    /** Largest number of tag sightings. */
    public static final int MAX_SIGHTINGS = 256;

    /** Smallest number of tag sightings for a solve. */
    public static final int MIN_SIGHTINGS = 6;

    /** Expected error of a tag direction, radians. */
    public static final double DIRECTION_SIGMA_RAD = 0.002;

    /** Expected relative error of a tag distance. */
    public static final double DISTANCE_SIGMA = 0.015;

    /** Expected error of the camera's distance scale. */
    public static final double SCALE_SIGMA = 0.02;

    private static final int FORWARD = 0;
    private static final int LEFT = 1;
    private static final int HEIGHT = 2;
    private static final int PITCH = 3;
    private static final int YAW = 4;
    private static final int SHIFT_X = 5;
    private static final int SHIFT_Y = 6;
    private static final int SCALE = 7;
    private static final int UNKNOWNS = 8;
    private static final int PER_SIGHTING = 3;
    private static final int MAX_ITERATIONS = 20;
    private static final double STEP = 1.0e-6;
    private static final double CONVERGED = 1.0e-9;
    private static final double MIN_DEPTH_M = 0.05;
    private static final double MIN_PIVOT_RATIO = 1.0e-10;

    /** Result of the last solve. */
    public static final class Result {
        /** Camera position ahead of the robot center. */
        public double forwardM;

        /** Camera position left of the robot center. */
        public double leftM;

        /** Camera height above the floor. */
        public double heightM;

        /** Camera tilt above horizontal. */
        public double pitchRad;

        /** Camera yaw, plus = turned left. */
        public double yawRad;

        /** Common shift of all tags along field x. */
        public double shiftXM;

        /** Common shift of all tags along field y. */
        public double shiftYM;

        /** Measured distance divided by true distance. */
        public double distanceScale;

        /** Typical direction error that is left after the fit. */
        public double rmsDirectionRad;

        /** Largest direction error that is left after the fit. */
        public double maxDirectionRad;

        /** True if the fit converged to finite numbers. */
        public boolean solved;
    }

    private final double[] cosHeading = new double[MAX_SIGHTINGS];
    private final double[] sinHeading = new double[MAX_SIGHTINGS];
    private final double[] toTagX = new double[MAX_SIGHTINGS];
    private final double[] toTagY = new double[MAX_SIGHTINGS];
    private final double[] tagZ = new double[MAX_SIGHTINGS];
    private final double[] seenRight = new double[MAX_SIGHTINGS];
    private final double[] seenDown = new double[MAX_SIGHTINGS];
    private final double[] seenDepth = new double[MAX_SIGHTINGS];
    private final double[] values = new double[UNKNOWNS];
    private final double[] trial = new double[UNKNOWNS];
    private final double[] error = new double[MAX_SIGHTINGS * PER_SIGHTING + 1];
    private final double[] errorAbove = new double[error.length];
    private final double[] errorBelow = new double[error.length];
    private final double[][] slope = new double[UNKNOWNS][error.length];
    private final double[][] normal = new double[UNKNOWNS][UNKNOWNS + 1];
    private final Result result = new Result();
    private int count;

    /** Forgets all sightings. */
    public void reset() {
        count = 0;
        result.solved = false;
    }

    /** Returns the number of recorded sightings. */
    public int getCount() {
        return count;
    }

    /** Returns the result of the last solve. */
    public Result getResult() {
        return result;
    }

    /**
     * Records one tag seen from one robot pose.
     *
     * @return false if a number is not usable or the storage is full
     */
    public boolean record(
            double robotXM, double robotYM, double robotHeadingRad,
            double tagXM, double tagYM, double tagZM,
            double rightM, double downM, double depthM) {
        double sum = robotXM + robotYM + robotHeadingRad + tagXM + tagYM + tagZM
                + rightM + downM + depthM;
        if (count >= MAX_SIGHTINGS || !Double.isFinite(sum) || depthM < MIN_DEPTH_M) {
            return false;
        }
        cosHeading[count] = Math.cos(robotHeadingRad);
        sinHeading[count] = Math.sin(robotHeadingRad);
        toTagX[count] = tagXM - robotXM;
        toTagY[count] = tagYM - robotYM;
        tagZ[count] = tagZM;
        seenRight[count] = rightM / depthM;
        seenDown[count] = downM / depthM;
        seenDepth[count] = depthM;
        count++;
        return true;
    }

    /** Solves the camera mount, starting from the expected mount. */
    public Result solve(
            double forwardM, double leftM, double heightM, double pitchRad, double yawRad) {
        result.solved = false;
        values[FORWARD] = forwardM;
        values[LEFT] = leftM;
        values[HEIGHT] = heightM;
        values[PITCH] = pitchRad;
        values[YAW] = yawRad;
        values[SHIFT_X] = 0.0;
        values[SHIFT_Y] = 0.0;
        values[SCALE] = 1.0;
        if (count < MIN_SIGHTINGS) {
            return result;
        }
        boolean converged = false;
        for (int i = 0; i < MAX_ITERATIONS && !converged; i++) {
            if (!computeErrors(values, error) || !fillNormalEquations() || !eliminate()) {
                return result;
            }
            double largest = 0.0;
            for (int j = 0; j < UNKNOWNS; j++) {
                double change = normal[j][UNKNOWNS] / normal[j][j];
                values[j] += change;
                largest = Math.max(largest, Math.abs(change));
            }
            if (!Double.isFinite(largest)) {
                return result;
            }
            converged = largest < CONVERGED;
        }
        if (converged && computeErrors(values, error)) {
            storeResult();
        }
        return result;
    }

    private void storeResult() {
        double sum = 0.0;
        double largest = 0.0;
        for (int i = 0; i < count; i++) {
            double right = error[i * PER_SIGHTING] * DIRECTION_SIGMA_RAD;
            double down = error[i * PER_SIGHTING + 1] * DIRECTION_SIGMA_RAD;
            double squared = right * right + down * down;
            sum += squared;
            largest = Math.max(largest, squared);
        }
        result.forwardM = values[FORWARD];
        result.leftM = values[LEFT];
        result.heightM = values[HEIGHT];
        result.pitchRad = values[PITCH];
        result.yawRad = values[YAW];
        result.shiftXM = values[SHIFT_X];
        result.shiftYM = values[SHIFT_Y];
        result.distanceScale = values[SCALE];
        result.rmsDirectionRad = Math.sqrt(sum / (2.0 * count));
        result.maxDirectionRad = Math.sqrt(largest);
        result.solved = true;
    }

    private boolean computeErrors(double[] mount, double[] out) {
        double cosPitch = Math.cos(mount[PITCH]);
        double sinPitch = Math.sin(mount[PITCH]);
        double cosYaw = Math.cos(mount[YAW]);
        double sinYaw = Math.sin(mount[YAW]);
        for (int i = 0; i < count; i++) {
            double dx = toTagX[i] + mount[SHIFT_X];
            double dy = toTagY[i] + mount[SHIFT_Y];
            double forward = dx * cosHeading[i] + dy * sinHeading[i] - mount[FORWARD];
            double left = -dx * sinHeading[i] + dy * cosHeading[i] - mount[LEFT];
            double up = tagZ[i] - mount[HEIGHT];
            double ahead = forward * cosYaw + left * sinYaw;
            double aside = -forward * sinYaw + left * cosYaw;
            double depth = ahead * cosPitch + up * sinPitch;
            double down = ahead * sinPitch - up * cosPitch;
            if (!(depth > MIN_DEPTH_M)) {
                return false;
            }
            int row = i * PER_SIGHTING;
            out[row] = (seenRight[i] + aside / depth) / DIRECTION_SIGMA_RAD;
            out[row + 1] = (seenDown[i] - down / depth) / DIRECTION_SIGMA_RAD;
            out[row + 2] = (seenDepth[i] / depth - mount[SCALE]) / DISTANCE_SIGMA;
        }
        out[count * PER_SIGHTING] = (1.0 - mount[SCALE]) / SCALE_SIGMA;
        return true;
    }

    private boolean fillNormalEquations() {
        int rows = count * PER_SIGHTING + 1;
        for (int j = 0; j < UNKNOWNS; j++) {
            System.arraycopy(values, 0, trial, 0, UNKNOWNS);
            trial[j] = values[j] + STEP;
            if (!computeErrors(trial, errorAbove)) {
                return false;
            }
            trial[j] = values[j] - STEP;
            if (!computeErrors(trial, errorBelow)) {
                return false;
            }
            for (int row = 0; row < rows; row++) {
                slope[j][row] = (errorAbove[row] - errorBelow[row]) / (2.0 * STEP);
            }
        }
        for (int i = 0; i < UNKNOWNS; i++) {
            for (int j = 0; j < UNKNOWNS; j++) {
                normal[i][j] = 0.0;
                for (int row = 0; row < rows; row++) {
                    normal[i][j] += slope[i][row] * slope[j][row];
                }
            }
            normal[i][UNKNOWNS] = 0.0;
            for (int row = 0; row < rows; row++) {
                normal[i][UNKNOWNS] -= slope[i][row] * error[row];
            }
        }
        return true;
    }

    /** Gauss-Jordan without row swaps, which is safe for a positive definite matrix. */
    private boolean eliminate() {
        for (int i = 0; i < UNKNOWNS; i++) {
            trial[i] = normal[i][i];
        }
        for (int i = 0; i < UNKNOWNS; i++) {
            if (!(normal[i][i] > trial[i] * MIN_PIVOT_RATIO)) {
                return false;
            }
            for (int k = 0; k < UNKNOWNS; k++) {
                if (k == i) {
                    continue;
                }
                double factor = normal[k][i] / normal[i][i];
                for (int j = i; j <= UNKNOWNS; j++) {
                    normal[k][j] -= factor * normal[i][j];
                }
            }
        }
        return true;
    }
}
