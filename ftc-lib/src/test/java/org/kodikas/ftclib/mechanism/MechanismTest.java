package org.kodikas.ftclib.mechanism;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import org.junit.Test;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.math.MathUtil;

public class MechanismTest {
    private static final double DT = 0.02;
    private static final double LEVEL = 0.20;
    private static final double LOW = Math.toRadians(-40.0);
    private static final double HIGH = Math.toRadians(150.0);

    /** Something with weight and friction. Motor power gives a force, the rest slows it down. */
    private static final class World {
        final boolean arm;
        final double low;
        final double high;
        final double ticksPerUnit;
        double strength = 60.0;
        double drag = 50.0;
        double at;
        double speed;
        double blockedAbove = 99.0;
        double tooHeavy;
        int shake;
        int loop;
        int startTicks;
        boolean unplugged;

        World(boolean arm, double low, double high, double ticksPerUnit) {
            this.arm = arm;
            this.low = low;
            this.high = high;
            this.ticksPerUnit = ticksPerUnit;
            at = low;
        }

        int ticks() {
            return unplugged ? 0 : startTicks + (int) Math.round((at - low) * ticksPerUnit)
                    + (loop % 2 == 0 ? shake : 0);
        }

        void step(double power, double dt) {
            loop++;
            for (int i = 0; i < 10; i++) {
                double weight = (arm ? LEVEL * Math.cos(at) : 0.12) + tooHeavy;
                speed += (strength * (power - weight) - drag * speed) * dt / 10;
                at += speed * dt / 10;
                double top = Math.min(high, blockedAbove);
                if (at <= low && speed < 0.0 || at >= top && speed > 0.0) {
                    at = MathUtil.clamp(at, low, top);
                    speed = 0.0;
                }
            }
        }
    }

    private static CachedMotor motor() {
        return new CachedMotor(null, PowerBudgeter.PriorityTier.CRITICAL_BALLISTICS, null, 0.0);
    }

    private static World liftWorld() {
        return new World(false, 0.0, 0.63, 4000.0);
    }

    private static Lift lift(World world, CachedMotor... motors) {
        return new Lift(3, world::ticks, 4000.0, 0.60, 0.12, new PidController(8.0, 0.0, 0.5, 0.0), motors);
    }

    private static World armWorld() {
        World world = new World(true, LOW, HIGH + 0.1, 500.0);
        world.strength = 200.0;
        world.drag = 20.0;
        return world;
    }

    private static Arm arm(World world, CachedMotor motor) {
        return new Arm(4, world::ticks, 500.0, LOW, HIGH, LEVEL, new PidController(1.5, 0.0, 0.1, 0.0), motor);
    }

    private static void run(PositionMechanism mechanism, World world, CachedMotor motor, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            mechanism.readSensors(DT);
            mechanism.compute(DT);
            mechanism.writeActuators();
            world.step(motor.getLastAppliedPower(), DT);
        }
    }

    // ------------------------------------------------------------------ PID

    @Test
    public void everyPartOfThePidDoesItsJob() {
        assertEquals(1.2, new PidController(4.0, 0.0, 0.0, 0.0).calculate(0.5, 0.2, DT), 1.0e-12);
        PidController onlyI = new PidController(0.0, 1.0, 0.0, 0.2);
        assertEquals(0.02, onlyI.calculate(1.0, 0.0, DT), 1.0e-12);
        for (int i = 0; i < 1000; i++) {
            onlyI.calculate(1.0, 0.0, DT);
        }
        assertEquals("the I part is limited", 0.2, onlyI.calculate(1.0, 0.0, DT), 1.0e-12);
        onlyI.reset();
        assertEquals(0.02, onlyI.calculate(1.0, 0.0, DT), 1.0e-12);

        PidController onlyD = new PidController(0.0, 0.0, 0.5, 0.0);
        assertEquals(0.0, onlyD.calculate(9.0, 0.0, DT), 0.0);
        assertEquals("a new target gives no jerk", 0.0, onlyD.calculate(-9.0, 0.0, DT), 0.0);
        assertEquals("it brakes", -0.25, onlyD.calculate(9.0, 0.01, DT), 1.0e-12);
        assertEquals("no time has passed", 0.0, onlyD.calculate(9.0, 0.02, 0.0), 0.0);
    }

    @Test
    public void thePidSurvivesBadNumbersAndRefusesBadGains() {
        PidController pid = new PidController(2.0, 1.0, 0.5, 0.3);
        pid.calculate(1.0, 0.0, DT);
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
            assertEquals(0.0, pid.calculate(bad, 0.0, DT), 0.0);
            assertEquals(0.0, pid.calculate(1.0, bad, DT), 0.0);
            assertTrue(Double.isFinite(pid.calculate(1.0, 0.0, bad)));
            assertThrows(IllegalArgumentException.class, () -> pid.setGains(bad, 0.0, 0.0, 0.0));
            assertThrows(IllegalArgumentException.class, () -> pid.setGains(0.0, bad, 0.0, 0.0));
            assertThrows(IllegalArgumentException.class, () -> pid.setGains(0.0, 0.0, bad, 0.0));
            assertThrows(IllegalArgumentException.class, () -> pid.setGains(0.0, 0.0, 0.0, bad));
        }
        assertThrows(IllegalArgumentException.class, () -> new PidController(-1.0, 0.0, 0.0, 0.0));
        assertThrows("I without a limit does nothing",
                IllegalArgumentException.class, () -> new PidController(1.0, 0.5, 0.0, 0.0));
        assertEquals(2.04, pid.calculate(1.0, 0.0, DT), 1.0e-12);
        pid.setGains(3.0, 0.0, 0.0, 0.0);
        assertEquals("the old I part is gone", 3.0, pid.calculate(1.0, 0.0, DT), 1.0e-12);
    }

    // ------------------------------------------------------------------ Lift

    @Test
    public void theLiftReachesEveryHeightAndHoldsIt() {
        for (double[] kind : new double[][] {{60.0, 50.0}, {25.0, 8.0}}) {
            World world = liftWorld();
            world.strength = kind[0];
            world.drag = kind[1];
            world.startTicks = 777; // the encoder does not have to start at zero
            CachedMotor left = motor();
            CachedMotor right = motor();
            Lift lift = lift(world, left, right);
            for (double target : new double[] {0.30, 0.60, 0.05, 0.45, 0.0}) {
                lift.goTo(target);
                run(lift, world, left, 2.5);
                for (int i = 0; i < 50; i++) {
                    run(lift, world, left, DT);
                    assertTrue(lift.isThere());
                    assertEquals(target, world.at, 0.012);
                    assertEquals(world.at, lift.getPosition(), 0.02);
                    assertEquals(left.getLastAppliedPower(), right.getLastAppliedPower(), 0.0);
                }
            }
            assertEquals("no power at the bottom", 0.0, left.getLastAppliedPower(), 0.0);
        }
    }

    @Test
    public void nothingMovesBeforeTheFirstTargetAndAfterStop() {
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        run(lift, world, motor, 0.5);
        assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
        assertTrue(Double.isNaN(lift.getTarget()));
        assertFalse(lift.isThere());
        lift.goTo(0.5);
        run(lift, world, motor, 0.2);
        assertTrue(motor.getLastAppliedPower() > 0.0);
        lift.stop();
        assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
        run(lift, world, motor, 0.5);
        assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
        assertFalse(lift.isThere());
        lift.goTo(0.3);
        run(lift, world, motor, 2.5);
        assertTrue(lift.isThere());
    }

    @Test
    public void targetsAndPowerStayInsideTheLimits() {
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        lift.goTo(9.0);
        assertEquals(0.60, lift.getTarget(), 0.0);
        run(lift, world, motor, DT);
        assertEquals(1.0, motor.getLastAppliedPower(), 0.0);
        run(lift, world, motor, 2.0);
        lift.goTo(-9.0);
        assertEquals(0.0, lift.getTarget(), 0.0);
        run(lift, world, motor, DT);
        assertEquals("gravity helps on the way down", -0.40, motor.getLastAppliedPower(), 0.0);
        lift.limitPower(0.5, 0.2);
        run(lift, world, motor, DT);
        assertEquals(-0.2, motor.getLastAppliedPower(), 0.0);
        run(lift, world, motor, 5.0);
        lift.goTo(0.6);
        run(lift, world, motor, DT);
        assertEquals(0.5, motor.getLastAppliedPower(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> lift.goTo(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> lift.limitPower(0.12, 0.2));
        assertThrows(IllegalArgumentException.class, () -> lift.limitPower(1.1, 0.2));
        assertThrows(IllegalArgumentException.class, () -> lift.limitPower(0.5, 0.0));
        assertThrows(IllegalArgumentException.class, () -> lift.limitPower(0.5, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> lift.setTolerance(0.0));
    }

    @Test
    public void aBlockedLiftADeadEncoderOrAReversedOneStopsTheMotor() {
        for (int fault = 0; fault < 5; fault++) {
            World world = liftWorld();
            if (fault == 0) {
                world.blockedAbove = 0.10;
            } else if (fault == 1) {
                world.unplugged = true;
            } else if (fault == 2) {
                world.blockedAbove = 0.10;
                world.shake = 4; // the encoder shakes by 1 mm
            } else if (fault == 3) {
                world.blockedAbove = 0.10; // and very little power
            }
            CachedMotor motor = motor();
            Lift lift = fault == 4
                    ? new Lift(3, () -> -world.ticks(), 4000.0, 0.60, 0.12,
                            new PidController(8.0, 0.0, 0.5, 0.0), motor)
                    : lift(world, motor);
            if (fault == 3) {
                lift.limitPower(0.3, 0.3);
            }
            lift.goTo(0.60);
            run(lift, world, motor, 1.5);
            assertTrue("fault " + fault, lift.isJammed());
            assertFalse(lift.isThere());
            run(lift, world, motor, 3.0);
            assertEquals("stays off", 0.0, motor.getLastAppliedPower(), 0.0);
        }
    }

    @Test
    public void aCancelledMoveOfAJammedLiftDoesNotStartAgain() {
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        KodiScheduler scheduler = new KodiScheduler();
        run(lift, world, motor, 0.2);
        world.blockedAbove = 0.20;
        Command move = lift.moveTo(0.50, 30.0);
        scheduler.schedule(move);
        for (int i = 0; i < 500 && !lift.isJammed(); i++) {
            scheduler.tick(DT);
            run(lift, world, motor, DT);
        }
        assertTrue(lift.isJammed());
        scheduler.cancel(move);
        world.blockedAbove = 99.0;
        double highest = 0.0;
        for (int i = 0; i < 500; i++) {
            run(lift, world, motor, DT);
            highest = Math.max(highest, world.at);
        }
        assertTrue("went up to " + highest, highest < 0.30);
    }

    @Test
    public void aJammedLiftTriesAgainOnlyAfterAPause() {
        World world = liftWorld();
        world.blockedAbove = 0.10;
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        double onTime = 0.0;
        for (int i = 0; i < 1000; i++) {
            lift.goTo(0.60); // the mistake of calling it in every loop
            run(lift, world, motor, DT);
            onTime += motor.getLastAppliedPower() != 0.0 ? DT : 0.0;
        }
        assertTrue("on for " + onTime + " of 20 s", onTime < 8.0);
        world.blockedAbove = 99.0;
        lift.goTo(0.30);
        run(lift, world, motor, 3.5);
        assertFalse(lift.isJammed());
        assertTrue(lift.isThere());
        assertEquals(0.30, world.at, 0.012);
    }

    @Test
    public void movingWithAStickInEveryLoopStaysSmooth() {
        World world = liftWorld();
        world.strength = 25.0;
        world.drag = 8.0;
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        double target = 0.0;
        for (int i = 0; i < 150; i++) {
            target = Math.min(0.40, target + 0.2 * DT);
            lift.goTo(target);
            run(lift, world, motor, DT);
            assertFalse(lift.isJammed());
            assertTrue(world.at < target + 0.02);
        }
        assertEquals(0.40, world.at, 0.02);
    }

    @Test
    public void youCanTellTheLiftWhereItIs() {
        World world = liftWorld();
        world.at = 0.25; // it was still up when the OpMode started
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        lift.setPosition(0.25);
        assertEquals(0.25, lift.getPosition(), 1.0e-9);
        lift.goTo(0.40);
        run(lift, world, motor, 2.5);
        assertEquals(0.40, world.at, 0.012);
        assertThrows(IllegalArgumentException.class, () -> lift.setPosition(Double.NaN));
    }

    // ------------------------------------------------------------------ Arm

    @Test
    public void theArmReachesEveryAngleAndHoldsIt() {
        World world = armWorld();
        CachedMotor motor = motor();
        Arm arm = arm(world, motor);
        assertEquals(LOW, arm.getPosition(), 1.0e-9);
        for (double degrees : new double[] {0.0, 80.0, 140.0, 20.0, -40.0}) {
            arm.goTo(Math.toRadians(degrees));
            run(arm, world, motor, 4.0);
            assertTrue("at " + Math.toDegrees(world.at), arm.isThere());
            assertEquals(Math.toRadians(degrees), world.at, Math.toRadians(2.0));
            if (degrees != -40.0) {
                assertEquals(LEVEL * Math.cos(world.at), motor.getLastAppliedPower(), 0.06);
            }
        }
        assertEquals("rests on its stop", 0.0, motor.getLastAppliedPower(), 0.0);
    }

    @Test
    public void aBlockedArmStops() {
        World world = armWorld();
        world.blockedAbove = 0.0;
        CachedMotor motor = motor();
        Arm arm = arm(world, motor);
        arm.goTo(Math.toRadians(90.0));
        run(arm, world, motor, 2.0);
        assertTrue(arm.isJammed());
        assertEquals(0.0, motor.getLastAppliedPower(), 0.0);
    }

    @Test
    public void restingAtTheBottomCollectsNoIPart() {
        int[] ticks = {0};
        CachedMotor motor = motor();
        Lift lift = new Lift(3, () -> ticks[0], 4000.0, 0.60, 0.12,
                new PidController(8.0, 1.0, 0.0, 0.30), motor);
        lift.goTo(0.0);
        ticks[0] = 32; // 8 mm too high, close enough to rest
        for (int i = 0; i < 3000; i++) {
            lift.readSensors(DT);
            lift.compute(DT);
        }
        assertEquals(0.0, motor.getTargetPower(), 0.0);
        lift.goTo(0.05);
        lift.compute(DT);
        assertEquals(0.12 + 8.0 * 0.042 + 0.042 * DT, motor.getTargetPower(), 1.0e-9);
    }

    @Test
    public void aWeakPushNextToTheTargetIsNoticedToo() {
        World world = liftWorld();
        world.blockedAbove = 0.415;
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        lift.goTo(0.40);
        run(lift, world, motor, 2.0);
        lift.goTo(0.45);
        run(lift, world, motor, 1.0);
        assertFalse("friction may need a moment", lift.isJammed());
        run(lift, world, motor, 2.0);
        assertTrue(lift.isJammed());

        World armWorld = armWorld();
        armWorld.blockedAbove = Math.toRadians(70.0);
        CachedMotor armMotor = motor();
        Arm arm = arm(armWorld, armMotor);
        arm.goTo(Math.toRadians(79.0));
        run(arm, armWorld, armMotor, 6.0);
        assertTrue(arm.isJammed());
    }

    @Test
    public void anEncoderThatCountsDownWorksWithNegativeTicks() {
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = new Lift(3, () -> -world.ticks(), -4000.0, 0.60, 0.12,
                new PidController(8.0, 0.0, 0.5, 0.0), motor);
        lift.goTo(0.40);
        run(lift, world, motor, 2.5);
        assertTrue(lift.isThere());
        assertEquals(0.40, world.at, 0.012);
    }

    @Test
    public void anArmPastTheTopNeedsPowerToComeBack() {
        Arm arm = new Arm(4, () -> 0, 500.0, LOW, HIGH, 0.45, new PidController(1.5, 0.0, 0.1, 0.0), motor());
        assertThrows(IllegalArgumentException.class, () -> arm.limitPower(0.60, 0.20));
        arm.limitPower(0.60, 0.45);
    }

    @Test
    public void aBadLoopTimeDoesNotLockAnything() {
        World world = liftWorld();
        world.blockedAbove = 0.10;
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        lift.goTo(0.60);
        run(lift, world, motor, 1.5);
        assertTrue(lift.isJammed());
        world.blockedAbove = 99.0;
        Command move = lift.moveTo(0.30, 1.0);
        move.init();
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -5.0}) {
            lift.readSensors(bad);
            lift.compute(bad);
            lift.writeActuators();
            move.execute(bad);
        }
        assertFalse(move.isFinished());
        for (int i = 0; i < 51; i++) {
            move.execute(DT);
        }
        assertTrue(move.isFinished());
        run(lift, world, motor, 3.0);
        assertTrue(lift.isThere());
        PidController pid = new PidController(2.0, 0.0, 0.0, 0.0);
        pid.calculate(1.0, 0.0, DT);
        assertEquals(0.0, pid.calculate(1.0, 1.0, 1.0e-320), 0.0);
    }

    // ------------------------------------------------------------------ Command

    @Test
    public void theCommandEndsWhenItIsThereOrWhenTheTimeIsUp() {
        for (boolean blocked : new boolean[] {false, true}) {
            World world = liftWorld();
            world.blockedAbove = blocked ? 0.10 : 99.0;
            CachedMotor motor = motor();
            Lift lift = lift(world, motor);
            KodiScheduler scheduler = new KodiScheduler();
            scheduler.registerSubsystem(lift);
            Command move = lift.moveTo(0.45, 2.0);
            assertEquals(1 << 3, move.requirementsMask());
            for (int again = 0; again < 2; again++) {
                scheduler.schedule(move);
                double time = 0.0;
                while (scheduler.isScheduled(move)) {
                    scheduler.tick(DT);
                    world.step(motor.getLastAppliedPower(), DT);
                    time += DT;
                    assertTrue(time < 2.1);
                }
                assertEquals(!blocked, lift.isThere());
                assertEquals(blocked, time > 1.95);
                assertEquals(blocked, lift.isJammed());
            }
        }
    }

    @Test
    public void anInterruptedMoveHoldsItsPlace() {
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(lift);
        Command up = lift.moveTo(0.60, 5.0);
        scheduler.schedule(up);
        for (int i = 0; i < 15; i++) {
            scheduler.tick(DT);
            world.step(motor.getLastAppliedPower(), DT);
        }
        double here = lift.getPosition();
        assertTrue(here > 0.05 && here < 0.55);
        scheduler.cancel(up);
        for (int i = 0; i < 150; i++) {
            scheduler.tick(DT);
            world.step(motor.getLastAppliedPower(), DT);
        }
        assertEquals(here, world.at, 0.02);
        Command low = lift.moveTo(0.10, 5.0);
        scheduler.schedule(low);
        scheduler.tick(DT);
        lift.stop();
        scheduler.cancel(low);
        scheduler.tick(DT);
        assertEquals("a stopped lift stays off", 0.0, motor.getLastAppliedPower(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> lift.moveTo(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> lift.moveTo(0.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> lift.moveTo(0.1, Double.POSITIVE_INFINITY));
    }

    // ------------------------------------------------------------------ Construction and memory

    @Test
    public void wrongNumbersAreRefused() {
        PidController pid = new PidController(1.0, 0.0, 0.0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> new Lift(16, () -> 0, 1.0, 1.0, 0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, null, 1.0, 1.0, 0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 0.0, 1.0, 0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 1.0, 0.0, 0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 1.0, 1.0, 0.6, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 1.0, 1.0, -0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 1.0, 1.0, 0.1, null, motor()));
        assertThrows(IllegalArgumentException.class, () -> new Lift(1, () -> 0, 1.0, 1.0, 0.1, pid));
        assertThrows(IllegalArgumentException.class,
                () -> new Lift(1, () -> 0, 1.0, 1.0, 0.1, pid, motor(), null));
        assertThrows(IllegalArgumentException.class,
                () -> new Arm(1, () -> 0, 1.0, 1.0, 1.0, 0.1, pid, motor()));
        assertThrows(IllegalArgumentException.class,
                () -> new Arm(1, () -> 0, 1.0, Double.NaN, 1.0, 0.1, pid, motor()));
    }

    @Test
    public void oneLoopCreatesNoGarbage() throws Exception {
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        World world = liftWorld();
        CachedMotor motor = motor();
        Lift lift = lift(world, motor);
        lift.goTo(0.3);
        run(lift, world, motor, 200.0);
        Object id = Thread.currentThread().getId();
        long least = Long.MAX_VALUE;
        for (int i = 0; i < 5; i++) {
            long before = (Long) allocated.invoke(bean, id);
            run(lift, world, motor, 20.0);
            least = Math.min(least, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue("bytes " + least, least < 2_000);
    }
}
