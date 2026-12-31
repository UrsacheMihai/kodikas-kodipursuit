package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.calibration.OriginReconciliationSolver;
import org.kodikas.ftclib.command.KodiOpMode;
import org.kodikas.ftclib.hardware.TelemetryCompact;

public class BugHuntTwoTest {

    @Test
    public void aSlowLoopReportsItsRealTimeAndAShortStep() throws Exception {
        List<Double> steps = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        KodiOpMode mode = new KodiOpMode() {
            @Override
            protected void onInit() {
            }

            @Override
            protected void onLoop(double dtSeconds) {
                steps.add(dtSeconds);
                times.add(getLastElapsedSeconds());
            }
        };
        mode.initialize();
        mode.startMatch();
        long startNs = System.nanoTime();
        for (int i = 0; i < 3; i++) {
            Thread.sleep(150);
            mode.stepNanoTimeLoop();
        }
        double realSec = (System.nanoTime() - startNs) * 1.0e-9;
        assertEquals(realSec, times.stream().mapToDouble(x -> x).sum(), 0.02);
        assertEquals(0.10, steps.get(2), 0.0);
        mode.tickLoop(0.02);
        assertEquals(0.02, mode.getLastElapsedSeconds(), 0.0);
        mode.tickLoop(0.5);
        assertEquals(0.5, mode.getLastElapsedSeconds(), 0.0);
        mode.tickLoop(Double.NaN);
        assertTrue(Double.isFinite(mode.getLastElapsedSeconds()));
    }

    @Test
    public void everyNumberLineOfALongScreenKeepsItsOwnValue() {
        List<Object> values = new ArrayList<>();
        Telemetry telemetry = (Telemetry) Proxy.newProxyInstance(
                Telemetry.class.getClassLoader(), new Class<?>[] {Telemetry.class},
                (proxy, method, args) -> {
                    if ("addData".equals(method.getName())) {
                        values.add(args[1]);
                    }
                    return method.getReturnType() == boolean.class ? (Object) true
                            : method.getReturnType() == int.class ? (Object) 0 : null;
                });
        TelemetryCompact screen = new TelemetryCompact(telemetry);
        for (int frame = 0; frame < 2; frame++) {
            values.clear();
            assertTrue(screen.beginTick(1_000_000_000L * (frame + 1)));
            for (int i = 0; i < 40; i++) {
                screen.addInt("line", 100 * frame + i);
            }
            screen.commitTick();
            for (int i = 0; i < 40; i++) {
                assertEquals(String.valueOf(100 * frame + i), values.get(i).toString());
            }
        }
    }

    @Test
    public void aRefusedShotTableChangesNothing() {
        BallisticProfile profile = new BallisticProfile(
                new double[] {0.75, 1.65, 2.45},
                new double[] {0.14, 0.40, 0.66},
                new double[] {0.16, 0.33, 0.49},
                new double[] {0.5, 0.5, 0.5});
        double hood = profile.evaluateHoodPitch(1.2);
        double flight = profile.evaluateTimeOfFlight(1.2);
        double[] any = {0.9, 0.1, 0.5};
        assertThrows(IllegalArgumentException.class,
                () -> profile.updateTable(new double[] {0.5, 1.0, 0.9}, any, any, any));
        assertThrows(IllegalArgumentException.class,
                () -> profile.updateTable(new double[] {0.5, 1.0, Double.NaN}, any, any, any));
        assertThrows(IllegalArgumentException.class,
                () -> profile.updateTable(new double[] {Double.NaN, 1.0, 1.5}, any, any, any));
        assertEquals(hood, profile.evaluateHoodPitch(1.2), 0.0);
        assertEquals(flight, profile.evaluateTimeOfFlight(1.2), 0.0);
    }

    @Test
    public void fewCornerStopsNeverPass() {
        OriginReconciliationSolver solver = new OriginReconciliationSolver();
        solver.reset(0.0);
        solver.recordCornerStop(0.0, 200.0, 200.0, 200.0, 200.0, false);
        solver.recordCornerStop(Math.PI, 220.0, 200.0, 200.0, 200.0, false);
        assertFalse(solver.solve(-60.0, -120.0).passed);
        solver.recordCornerStop(0.5 * Math.PI, 210.0, 190.0, 200.0, 200.0, false);
        assertFalse(solver.solve(-60.0, -120.0).passed);
        solver.recordCornerStop(1.5 * Math.PI, 210.0, 210.0, 200.0, 200.0, false);
        assertTrue(solver.solve(-60.0, -120.0).passed);
        assertEquals(-130.0, solver.getResult().xStrGeomMm, 1.0e-6);
    }
}
