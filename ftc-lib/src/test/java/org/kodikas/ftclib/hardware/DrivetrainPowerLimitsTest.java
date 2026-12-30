package org.kodikas.ftclib.hardware;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DrivetrainPowerLimitsTest {

    private static final double EPSILON = 1.0e-9;

    @Test
    public void voltageCompensationReservesCommonHeadroomForTheWheelGroup() {
        PowerBudgeter budgeter = new PowerBudgeter();
        budgeter.update(11.0);
        assertEquals(1.0, budgeter.limitDrivetrainRequestScale(1.0), EPSILON);
        budgeter.setDrivetrainVoltageNormalizationEnabled(true);

        double headroom = budgeter.limitDrivetrainRequestScale(1.0);
        assertEquals(11.0 / 12.0, headroom, EPSILON);
        assertEquals(1.0, budgeter.limitDrivetrainRequestScale(0.5), EPSILON);
        assertEquals(1.0, budgeter.limitDrivetrainRequestScale(Double.NaN), EPSILON);
        assertEquals(1.0, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.DRIVETRAIN, headroom, 1.0, 0.0, 0.02, 10.0), EPSILON);
        assertEquals(-0.5, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.DRIVETRAIN, -0.5 * headroom, -0.5, 0.0, 0.02, 10.0), EPSILON);
    }

    @Test
    public void voltageGainHandsOffContinuouslyAndPreservesLoadShedHysteresis() {
        PowerBudgeter budgeter = new PowerBudgeter();
        budgeter.setDrivetrainVoltageNormalizationEnabled(true);
        budgeter.update(10.6 - 1.0e-6);
        assertEquals(1.0, budgeter.getDrivetrainNormalizedScale(), 1.0e-6);
        budgeter.update(10.6);
        assertEquals(1.0, budgeter.getDrivetrainNormalizedScale(), EPSILON);
        budgeter.update(10.6 + 1.0e-6);
        assertEquals(1.0, budgeter.getDrivetrainNormalizedScale(), 1.0e-6);
        budgeter.update(10.8);
        assertEquals(1.0 + 0.5 * (12.0 / 10.8 - 1.0), budgeter.getDrivetrainNormalizedScale(), EPSILON);
        budgeter.update(11.0);
        assertEquals(12.0 / 11.0, budgeter.getDrivetrainNormalizedScale(), EPSILON);
        budgeter.update(13.8);
        assertEquals(12.0 / 13.8, budgeter.getDrivetrainNormalizedScale(), EPSILON);

        budgeter.update(9.5);
        budgeter.update(10.1);
        assertTrue(budgeter.isLoadShedActive());
        assertEquals(0.55, budgeter.getDrivetrainNormalizedScale(), EPSILON);
        assertEquals(1.0, budgeter.limitDrivetrainRequestScale(1.0), EPSILON);
        budgeter.update(10.2);
        assertFalse(budgeter.isLoadShedActive());
        assertEquals(budgeter.getDrivetrainScale(), budgeter.getDrivetrainNormalizedScale(), EPSILON);
    }

    @Test
    public void pluggingPowerObeysCurrentModelWhileReversingOrReducingAnExistingCommand() {
        PowerBudgeter budgeter = new PowerBudgeter();
        double wheelSpeed = 1.5;
        double backEmf = 0.263 * wheelSpeed / 0.048;
        double pluggingLimit = (6.5 * 1.30 - backEmf) / 12.0;

        double reversal = budgeter.computeDrivetrainPower(-1.0, 0.5, wheelSpeed, 0.02, 10.0);
        assertEquals(-pluggingLimit, reversal, EPSILON);
        assertEquals(6.5, (12.0 * Math.abs(reversal) + backEmf) / 1.30, EPSILON);
        assertEquals(pluggingLimit, budgeter.computeDrivetrainPower(1.0, 0.8, -wheelSpeed, 0.001, 10.0), EPSILON);
        assertEquals(0.0, budgeter.computeDrivetrainPower(-1.0, -0.5, 2.0, 0.02, 10.0), EPSILON);
        assertEquals(-pluggingLimit, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.DRIVETRAIN, -1.0, 0.5, wheelSpeed, Double.NaN, 10.0), EPSILON);
        assertEquals(-pluggingLimit, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.DRIVETRAIN, -1.0, 0.5, wheelSpeed, 0.02, 0.0), EPSILON);

        assertTrue(budgeter.isDrivetrainPluggingPowerAboveLimit(-0.020, wheelSpeed));
        assertFalse(budgeter.isDrivetrainPluggingPowerAboveLimit(-pluggingLimit, wheelSpeed));
        assertFalse(budgeter.isDrivetrainPluggingPowerAboveLimit(0.020, wheelSpeed));
        assertFalse(budgeter.isDrivetrainPluggingPowerAboveLimit(-0.020, Double.NaN));
    }

    @Test
    public void otherPriorityTiersRetainExistingReversalBehavior() {
        PowerBudgeter budgeter = new PowerBudgeter();
        assertEquals(-0.15, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.AUXILIARY, -1.0, 0.5, 1.5, 0.02, 10.0), EPSILON);
        assertEquals(-1.0, budgeter.computeBudgetedPower(
                PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, -1.0, 0.5, 1.5, 0.02, 0.0), EPSILON);
    }
}
