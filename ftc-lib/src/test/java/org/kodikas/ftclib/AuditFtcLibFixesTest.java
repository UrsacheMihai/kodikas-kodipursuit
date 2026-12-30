package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.PwmControl;
import com.qualcomm.robotcore.hardware.Servo;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.ballistics.ShotSolution;
import org.kodikas.ftclib.ballistics.SotmSolver;
import org.kodikas.ftclib.hardware.CachedServo;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/**
 * Regression suite for {@code :ftc-lib} audit fixes ({@code SH-P1-2}, {@code HW-P2-1},
 * {@code SH-P2-3}, and {@code SH-P1-1} solver seam).
 */
public class AuditFtcLibFixesTest {

    @Test
    public void testBlindSpotTurnSignStaysLatchedAcrossHysteresisBand() {
        BallisticProfile profile = BallisticProfile.createDefault();
        SotmSolver solver = new SotmSolver(profile, 0.0, 0.0);
        ShotSolution solution = new ShotSolution();
        ChassisSpeeds zeroVel = ChassisSpeeds.of(0.0, 0.0, 0.0);
        Vec2d targetAhead = Vec2d.of(2.0, 0.0);
        double softLimitRad = solver.getSoftLimitRad();

        // 1. Positive wrap path: +150 deg -> -175 deg -> -134 deg -> -95 deg -> -90 deg
        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(-150.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertFalse(solution.stowed);
        assertEquals(softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec > 0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(175.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertFalse(solution.stowed);
        assertEquals(softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec > 0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(134.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertFalse(solution.stowed);
        assertEquals(softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec > 0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(95.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertFalse(solution.stowed);
        assertEquals(softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec > 0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(90.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertFalse(solution.stowed);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);

        // 2. Negative wrap path: -150 deg -> +175 deg -> +134 deg -> +91 deg -> +90 deg
        solver.resetReadinessLatch();
        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(150.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(-175.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(-134.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(-91.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);

        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(-90.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec > 0.5);

        // 3. Latch must NOT trigger when |psiInst| enters directly at <= 135 deg
        solver.resetReadinessLatch();
        solver.solve(
                Pose2d.of(0.0, 0.0, Math.toRadians(120.0)),
                zeroVel,
                targetAhead,
                1,
                false,
                false,
                true,
                solution);
        assertEquals(-softLimitRad, solution.turretYawRad, 1.0e-6);
        assertTrue(solution.headingAssistOmegaRadPerSec < -0.5);
    }

    @Test
    public void testCachedServoSetPwmRangeUsReportsUnsupportedServo() {
        CachedServo nullServo = new CachedServo(null);
        assertFalse(nullServo.isPwmRangeApplied());
        assertFalse(nullServo.setPwmRangeUs(500.0, 2500.0));
        assertFalse(nullServo.isPwmRangeApplied());

        Servo plainServo = (Servo) Proxy.newProxyInstance(
                Servo.class.getClassLoader(),
                new Class<?>[] {Servo.class},
                createDefaultProxyHandler(null));
        CachedServo unsupportedCached = new CachedServo(plainServo);
        assertFalse(unsupportedCached.isPwmRangeApplied());
        assertFalse(unsupportedCached.setPwmRangeUs(500.0, 2500.0));
        assertFalse(unsupportedCached.isPwmRangeApplied());

        final PwmControl.PwmRange[] capturedRange = new PwmControl.PwmRange[1];
        Servo pwmCapableServo = (Servo) Proxy.newProxyInstance(
                Servo.class.getClassLoader(),
                new Class<?>[] {Servo.class, PwmControl.class},
                createDefaultProxyHandler(capturedRange));
        CachedServo supportedCached = new CachedServo(pwmCapableServo);
        assertFalse(supportedCached.isPwmRangeApplied());
        assertFalse(supportedCached.setPwmRangeUs(2500.0, 500.0));
        assertFalse(supportedCached.isPwmRangeApplied());
        assertFalse(supportedCached.setPwmRangeUs(Double.NaN, 2500.0));
        assertFalse(supportedCached.isPwmRangeApplied());

        assertTrue(supportedCached.setPwmRangeUs(500.0, 2500.0));
        assertTrue(supportedCached.isPwmRangeApplied());
        assertNotNull(capturedRange[0]);
        assertEquals(500.0, capturedRange[0].usPulseLower, 1.0e-9);
        assertEquals(2500.0, capturedRange[0].usPulseUpper, 1.0e-9);
    }

    @Test
    public void testBallisticProfileDefaultAndShotSolutionClearContract() {
        BallisticProfile profile = BallisticProfile.createDefault();
        assertEquals(4, profile.getKnotCount());
        assertEquals(BallisticProfile.HOOD_MIN_SAFE_NORMALIZED, profile.getHoodMinClamp(), 1.0e-9);
        assertEquals(BallisticProfile.HOOD_MAX_SAFE_NORMALIZED, profile.getHoodMaxClamp(), 1.0e-9);
        assertEquals(BallisticProfile.DEFAULT_WARM_IDLE_POWER, profile.getWarmIdlePower(), 1.0e-9);

        double prevDistance = profile.getDistanceKnot(0);
        double prevHood = profile.getHoodPitchKnot(0);
        double prevTof = profile.getTofKnot(0);
        double prevPower = profile.getScoringPowerKnot(0);
        for (int i = 1; i < profile.getKnotCount(); i++) {
            double d = profile.getDistanceKnot(i);
            double h = profile.getHoodPitchKnot(i);
            double t = profile.getTofKnot(i);
            double p = profile.getScoringPowerKnot(i);
            assertTrue(d > prevDistance);
            assertTrue(h >= prevHood);
            assertTrue(t > prevTof);
            assertTrue(p >= prevPower);
            prevDistance = d;
            prevHood = h;
            prevTof = t;
            prevPower = p;
        }

        ShotSolution solution = new ShotSolution();
        assertEquals(0.0, solution.leadedTurretYawRad, 1.0e-12);
        assertEquals(BallisticProfile.HOOD_MIN_SAFE_NORMALIZED, solution.hoodPitchNormalized, 1.0e-12);
        assertEquals(BallisticProfile.DEFAULT_WARM_IDLE_POWER, solution.flywheelPower, 1.0e-12);

        SotmSolver solver = new SotmSolver(profile, 0.0, 0.0);
        solver.setServoPhaseLagSec(0.045);
        Pose2d pose = Pose2d.of(0.0, 0.0, 0.0);
        ChassisSpeeds rotatingVel = ChassisSpeeds.of(0.0, 0.0, 2.0);
        Vec2d target = Vec2d.of(2.0, 0.0);

        solver.solve(pose, rotatingVel, target, 1, false, false, true, solution);
        assertFalse(solution.stowed);
        assertEquals(0.0, solution.turretYawRad, 1.0e-9);
        assertEquals(-2.0 * 0.045, solution.leadedTurretYawRad, 1.0e-6);
        assertEquals(
                solver.servoNormalizedToYawRad(solution.turretServoNormalized),
                solution.leadedTurretYawRad,
                1.0e-6);

        // Verify backlash offset affects servo PWM while leadedTurretYawRad preserves clampedLeadedYaw
        double halfBacklash = Math.toRadians(1.2);
        solver.setBacklashHalfAngleRad(halfBacklash);
        solver.solve(pose, rotatingVel, target, 1, false, false, true, solution);
        assertEquals(-2.0 * 0.045, solution.leadedTurretYawRad, 1.0e-6);
        assertEquals(
                solution.leadedTurretYawRad - halfBacklash,
                solver.servoNormalizedToYawRad(solution.turretServoNormalized),
                1.0e-6);

        // Copy and clear contract
        ShotSolution copy = new ShotSolution();
        copy.copyFrom(solution);
        assertEquals(solution.leadedTurretYawRad, copy.leadedTurretYawRad, 1.0e-12);
        copy.clear();
        assertEquals(0.0, copy.leadedTurretYawRad, 1.0e-12);
        assertEquals(0.0, copy.turretYawRad, 1.0e-12);
        assertEquals(0.0, copy.phaseLeadRad, 1.0e-12);
        assertEquals(0.50, copy.turretServoNormalized, 1.0e-12);
        assertEquals(BallisticProfile.HOOD_MIN_SAFE_NORMALIZED, copy.hoodPitchNormalized, 1.0e-12);
        assertEquals(BallisticProfile.DEFAULT_WARM_IDLE_POWER, copy.flywheelPower, 1.0e-12);

        // Stowed must clear leadedTurretYawRad to 0.0
        solver.solve(pose, rotatingVel, target, 1, false, true, true, solution);
        assertTrue(solution.stowed);
        assertEquals(0.0, solution.leadedTurretYawRad, 1.0e-12);
    }

    private static InvocationHandler createDefaultProxyHandler(
            final PwmControl.PwmRange[] capturedRangeOut) {
        return new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) {
                if (capturedRangeOut != null
                        && "setPwmRange".equals(method.getName())
                        && args != null
                        && args.length == 1
                        && args[0] instanceof PwmControl.PwmRange) {
                    capturedRangeOut[0] = (PwmControl.PwmRange) args[0];
                }
                Class<?> ret = method.getReturnType();
                if (ret == boolean.class) {
                    return Boolean.FALSE;
                }
                if (ret == int.class) {
                    return Integer.valueOf(0);
                }
                if (ret == double.class) {
                    return Double.valueOf(0.0);
                }
                return null;
            }
        };
    }
}
