package org.kodikas.ftclib.hardware;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Centralized REV Control Hub and Expansion Hub bulk-cache manager.
 *
 * <p>Configures all discovered {@link LynxModule} instances to {@link LynxModule.BulkCachingMode#MANUAL}
 * at initialization and executes a smart asymmetric bulk-cache clearing policy on every loop tick:</p>
 * <ul>
 *   <li><b>Control Hub (Parent)</b>: Cleared on every tick ({@code 0 ms} internal bus overhead) and
 *       provides the zero-cost bulk battery voltage measurement \(V_{\text{batt}}\).</li>
 *   <li><b>Expansion Hub (RS-485 Child)</b>: Readers call {@link #ensureExpansionCacheFresh()}
 *       to share one snapshot per tick. Explicit requests, startup and retries clear at stage 1.</li>
 *   <li><b>External Servo Power Injector Awareness</b>: Tracks whether servos are powered via an
 *       independent external 6V/7.4V Servo Power Injector so servo load is excluded from the
 *       12V hub regulator brownout model.</li>
 * </ul>
 *
 * <p>Allocation guarantee: {@code 0 bytes/tick} inside {@link #clearBulkCaches()} after hub discovery.</p>
 */
public final class LynxHubManager {

    /** Nominal full battery voltage in volts used before the first hardware read. */
    public static final double DEFAULT_NOMINAL_VOLTAGE = 12.0;

    /** Default monotonic battery voltage ADC poll interval in nanoseconds (20 ms = 50 Hz). */
    public static final long DEFAULT_VOLTAGE_POLL_INTERVAL_NS = 20_000_000L;

    /** Default exponential moving average (EMA) time constant in seconds for battery voltage smoothing. */
    public static final double DEFAULT_VOLTAGE_EMA_TAU_SEC = 0.04;

    private static final int MAX_HUBS = 4;
    private static final long HUB_DISCOVERY_RETRY_INTERVAL_NS = 250_000_000L;

    private final LynxModule[] allHubs = new LynxModule[MAX_HUBS];
    private final LynxModule[] expansionHubs = new LynxModule[MAX_HUBS];
    private final boolean[] expansionConfigured = new boolean[MAX_HUBS];
    private LynxModule controlHub;
    private HardwareMap hubDiscoveryPending;
    private long lastHubDiscoveryAttemptNs;
    private boolean controlConfigured;
    private boolean controlCacheHealthy = true;
    private boolean expansionCacheHealthy = true;
    private boolean voltageHealthy;
    private VoltageSensor primaryVoltageSensor;

    private int allHubCount = 0;
    private int expansionHubCount = 0;

    private boolean expansionReadNeeded = true;
    private boolean expansionClearAttempted;
    private boolean expansionSkipRecorded;
    private boolean alwaysClearExpansionHub = false;
    private boolean hasExternalServoPowerInjector = true;

    private double latestBatteryVoltage = DEFAULT_NOMINAL_VOLTAGE;
    private double latestRawBatteryVoltage = DEFAULT_NOMINAL_VOLTAGE;
    private double voltageEmaTauSec = DEFAULT_VOLTAGE_EMA_TAU_SEC;
    private boolean voltageFilterSeeded = false;
    private long voltagePollIntervalNs = DEFAULT_VOLTAGE_POLL_INTERVAL_NS;
    private long lastVoltagePollNs = 0L;
    private long controlHubClearCount = 0L;
    private long expansionHubClearCount = 0L;
    private long expansionHubSkipCount = 0L;

    /**
     * Constructs a standalone hub manager for pure-JVM simulation or testing without a live {@link HardwareMap}.
     *
     * @param hasExternalServoPowerInjector {@code true} if servos are powered via an external Servo Power Injector
     */
    public LynxHubManager(boolean hasExternalServoPowerInjector) {
        this.hasExternalServoPowerInjector = hasExternalServoPowerInjector;
    }

    /**
     * Discovers all {@link LynxModule} and {@link VoltageSensor} instances from {@code hardwareMap}
     * and enforces {@link LynxModule.BulkCachingMode#MANUAL} on every hub.
     *
     * @param hardwareMap                   active FTC hardware map
     * @param hasExternalServoPowerInjector {@code true} if all servos are powered by an external Servo Power Injector
     */
    public LynxHubManager(HardwareMap hardwareMap, boolean hasExternalServoPowerInjector) {
        this.hasExternalServoPowerInjector = hasExternalServoPowerInjector;
        if (hardwareMap != null) {
            initFromHardwareMap(hardwareMap);
        }
    }

    private void initFromHardwareMap(HardwareMap hardwareMap) {
        hubDiscoveryPending = hardwareMap;
        discoverHubs();
        initVoltageFromHardwareMap(hardwareMap);
    }

    private void discoverHubs() {
        lastHubDiscoveryAttemptNs = System.nanoTime();
        List<LynxModule> modules;
        try {
            modules = hubDiscoveryPending.getAll(LynxModule.class);
        } catch (IllegalStateException | UncheckedIOException deviceFailure) {
            controlCacheHealthy = false;
            return;
        }
        hubDiscoveryPending = null;
        expansionReadNeeded = true;
        for (int i = 0; i < modules.size() && allHubCount < MAX_HUBS; i++) {
            LynxModule module = modules.get(i);
            if (module == null) {
                continue;
            }
            allHubs[allHubCount++] = module;
            if (module.isParent() && controlHub == null) {
                controlHub = module;
            } else {
                expansionHubs[expansionHubCount++] = module;
            }
        }
        if (controlHub == null && allHubCount > 0) {
            controlHub = allHubs[0];
            for (int i = 0; i < expansionHubCount; i++) {
                if (expansionHubs[i] == controlHub) {
                    for (int j = i; j < expansionHubCount - 1; j++) {
                        expansionHubs[j] = expansionHubs[j + 1];
                    }
                    expansionHubs[expansionHubCount - 1] = null;
                    expansionHubCount--;
                    break;
                }
            }
        }

        if (controlHub != null) {
            controlConfigured = configureManualCache(controlHub);
            controlCacheHealthy = controlConfigured;
        } else {
            controlCacheHealthy = false;
        }
        expansionCacheHealthy = true;
        for (int i = 0; i < expansionHubCount; i++) {
            expansionConfigured[i] = configureManualCache(expansionHubs[i]);
            expansionCacheHealthy &= expansionConfigured[i];
        }
    }

    private void initVoltageFromHardwareMap(HardwareMap hardwareMap) {
        VoltageSensor preferredControlHubSensor = null;
        double preferredControlHubVoltage = Double.NaN;
        VoltageSensor fallbackPositiveSensor = null;
        double fallbackPositiveVoltage = Double.NaN;
        VoltageSensor firstNonNullSensor = null;

        for (VoltageSensor sensor : hardwareMap.voltageSensor) {
            if (sensor == null) {
                continue;
            }
            if (firstNonNullSensor == null) {
                firstNonNullSensor = sensor;
            }
            boolean isControlHubNamed = isControlHubVoltageSensor(hardwareMap, sensor);
            double v = readVoltage(sensor);
            boolean validPositive = Double.isFinite(v) && v > 0.0;
            if (isControlHubNamed) {
                if (preferredControlHubSensor == null
                        || (validPositive && !Double.isFinite(preferredControlHubVoltage))) {
                    preferredControlHubSensor = sensor;
                    if (validPositive) {
                        preferredControlHubVoltage = v;
                    }
                }
                if (validPositive) {
                    break;
                }
            } else if (validPositive && fallbackPositiveSensor == null) {
                fallbackPositiveSensor = sensor;
                fallbackPositiveVoltage = v;
            }
        }

        if (preferredControlHubSensor != null && Double.isFinite(preferredControlHubVoltage)) {
            primaryVoltageSensor = preferredControlHubSensor;
            latestRawBatteryVoltage = preferredControlHubVoltage;
            latestBatteryVoltage = preferredControlHubVoltage;
            voltageFilterSeeded = true;
            lastVoltagePollNs = System.nanoTime();
        } else if (fallbackPositiveSensor != null) {
            primaryVoltageSensor = fallbackPositiveSensor;
            latestRawBatteryVoltage = fallbackPositiveVoltage;
            latestBatteryVoltage = fallbackPositiveVoltage;
            voltageFilterSeeded = true;
            lastVoltagePollNs = System.nanoTime();
        } else if (preferredControlHubSensor != null) {
            primaryVoltageSensor = preferredControlHubSensor;
        } else {
            primaryVoltageSensor = firstNonNullSensor;
        }
        voltageHealthy = voltageFilterSeeded;
    }

    private static boolean isControlHubVoltageSensor(HardwareMap hardwareMap, VoltageSensor sensor) {
        if (hardwareMap == null || sensor == null) {
            return false;
        }
        try {
            Set<String> names = hardwareMap.getNamesOf(sensor);
            if (names != null) {
                for (String name : names) {
                    if (name != null && name.toLowerCase(Locale.ROOT).contains("control hub")) {
                        return true;
                    }
                }
            }
        } catch (IllegalStateException | UncheckedIOException deviceFailure) {
        }
        return false;
    }

    /**
     * Stage-1 scheduler callback: clears the Control Hub bulk cache every tick, polls battery
     * voltage \(V_{\text{batt}}\) at a throttled {@code 50 Hz} ({@code 20 ms}) rate with EMA filtering,
     * and starts a new Expansion Hub read cycle.
     *
     * A failed hardware discovery is retried at a throttled interval. Once discovered,
     * the cache and voltage paths allocate no objects per tick.
     */
    public void clearBulkCaches() {
        if (hubDiscoveryPending != null
                && System.nanoTime() - lastHubDiscoveryAttemptNs >= HUB_DISCOVERY_RETRY_INTERVAL_NS) {
            discoverHubs();
        }
        if (controlHub != null) {
            if (!controlConfigured) {
                controlConfigured = configureManualCache(controlHub);
            }
            controlCacheHealthy = controlConfigured && clearCache(controlHub);
            if (controlCacheHealthy) {
                controlHubClearCount++;
            }
        }

        expansionClearAttempted = false;
        expansionSkipRecorded = false;
        if (expansionReadNeeded || alwaysClearExpansionHub || !expansionCacheHealthy) {
            ensureExpansionCacheFresh();
            expansionReadNeeded = false;
        } else if (expansionHubCount > 0) {
            expansionSkipRecorded = true;
            expansionHubSkipCount++;
        }

        if (primaryVoltageSensor != null) {
            long nowNs = System.nanoTime();
            if (lastVoltagePollNs == 0L || (nowNs - lastVoltagePollNs) >= voltagePollIntervalNs) {
                double dtSec = (lastVoltagePollNs == 0L)
                        ? 0.0
                        : Math.max(0.0, (nowNs - lastVoltagePollNs) * 1.0e-9);
                lastVoltagePollNs = nowNs;
                double v = readVoltage(primaryVoltageSensor);
                voltageHealthy = Double.isFinite(v) && v > 0.0;
                if (voltageHealthy) {
                    latestRawBatteryVoltage = v;
                    if (!voltageFilterSeeded || voltageEmaTauSec <= 1.0e-6 || dtSec <= 0.0) {
                        latestBatteryVoltage = v;
                        voltageFilterSeeded = true;
                    } else {
                        double alpha = 1.0 - Math.exp(-dtSec / voltageEmaTauSec);
                        latestBatteryVoltage += alpha * (v - latestBatteryVoltage);
                    }
                }
            }
        }
    }

    /**
     * Forces an immediate battery voltage read on the next or current call, bypassing the poll throttle
     * and re-seeding the voltage EMA filter.
     */
    public void forceVoltageRead() {
        lastVoltagePollNs = 0L;
        if (primaryVoltageSensor != null) {
            double v = readVoltage(primaryVoltageSensor);
            voltageHealthy = Double.isFinite(v) && v > 0.0;
            if (voltageHealthy) {
                latestRawBatteryVoltage = v;
                latestBatteryVoltage = v;
                voltageFilterSeeded = true;
                lastVoltagePollNs = System.nanoTime();
            }
        }
    }

    /**
     * Configures the minimum interval in milliseconds between hardware battery voltage sensor reads.
     *
     * @param ms poll interval in milliseconds ({@code >= 0})
     */
    public void setVoltagePollIntervalMs(int ms) {
        this.voltagePollIntervalNs = Math.max(0L, (long) ms * 1_000_000L);
    }

    /**
     * Invalidates the previous snapshot before the first read of this tick. A failed
     * clear suppresses reads until stage 1 retries on the next tick.
     *
     * @return whether the current tick can safely sample the Expansion Hub
     */
    public boolean ensureExpansionCacheFresh() {
        if (expansionClearAttempted) {
            return expansionCacheHealthy;
        }
        expansionClearAttempted = true;
        if (expansionSkipRecorded) {
            expansionHubSkipCount--;
        }
        expansionCacheHealthy = hubDiscoveryPending == null;
        for (int i = 0; i < expansionHubCount; i++) {
            if (!expansionConfigured[i]) {
                expansionConfigured[i] = configureManualCache(expansionHubs[i]);
            }
            expansionCacheHealthy &= expansionConfigured[i] && clearCache(expansionHubs[i]);
        }
        if (expansionCacheHealthy && expansionHubCount > 0) {
            expansionHubClearCount++;
        }
        return expansionCacheHealthy;
    }

    /**
     * Marks that an Expansion Hub sensor read is required on the upcoming bulk-cache clear.
     */
    public void markExpansionReadNeeded() {
        this.expansionReadNeeded = true;
    }

    /**
     * Configures whether the Expansion Hub bulk cache should be cleared unconditionally on every tick.
     *
     * @param alwaysClear {@code true} to clear every tick; {@code false} for on-demand RS-485 read skipping
     */
    public void setAlwaysClearExpansionHub(boolean alwaysClear) {
        this.alwaysClearExpansionHub = alwaysClear;
    }

    /**
     * Injects a deterministic simulated battery voltage reading immediately (used in pure-JVM tests),
     * seeding the EMA filter directly to {@code simulatedVoltageVolts}.
     *
     * @param simulatedVoltageVolts battery voltage in volts
     */
    public void setSimulatedBatteryVoltage(double simulatedVoltageVolts) {
        if (Double.isFinite(simulatedVoltageVolts) && simulatedVoltageVolts > 0.0) {
            this.voltageHealthy = true;
            this.latestRawBatteryVoltage = simulatedVoltageVolts;
            this.latestBatteryVoltage = simulatedVoltageVolts;
            this.voltageFilterSeeded = true;
        }
    }

    /**
     * Steps the battery voltage EMA filter using a simulated raw ADC voltage sample and timestep
     * (used in pure-JVM tests). Applies {@code alpha = 1 - exp(-dtSeconds / tau)}, seeding immediately
     * on the first valid sample or when {@code dtSeconds <= 0} or {@code tau <= 1e-6}.
     *
     * <p>Allocation guarantee: {@code 0 bytes/tick}.</p>
     *
     * @param rawVoltageVolts raw simulated battery voltage in volts
     * @param dtSeconds       elapsed step time in seconds
     */
    public void stepSimulatedBatteryVoltage(double rawVoltageVolts, double dtSeconds) {
        if (!Double.isFinite(rawVoltageVolts) || rawVoltageVolts <= 0.0) {
            return;
        }
        this.voltageHealthy = true;
        this.latestRawBatteryVoltage = rawVoltageVolts;
        if (!voltageFilterSeeded
                || voltageEmaTauSec <= 1.0e-6
                || !Double.isFinite(dtSeconds)
                || dtSeconds <= 0.0) {
            this.latestBatteryVoltage = rawVoltageVolts;
            this.voltageFilterSeeded = true;
        } else {
            double alpha = 1.0 - Math.exp(-dtSeconds / voltageEmaTauSec);
            this.latestBatteryVoltage += alpha * (rawVoltageVolts - this.latestBatteryVoltage);
        }
    }

    /**
     * Sets the exponential moving average (EMA) time constant in seconds for battery voltage smoothing.
     * Values {@code <= 1e-6} disable smoothing so raw reads pass through unattenuated.
     *
     * @param tauSec EMA time constant in seconds ({@code >= 0})
     */
    public void setVoltageEmaTauSec(double tauSec) {
        if (Double.isFinite(tauSec)) {
            this.voltageEmaTauSec = Math.max(0.0, tauSec);
        }
    }

    private static boolean configureManualCache(LynxModule module) {
        try {
            module.setBulkCachingMode(LynxModule.BulkCachingMode.MANUAL);
            return true;
        } catch (IllegalStateException | UncheckedIOException deviceFailure) {
            return false;
        }
    }

    private static boolean clearCache(LynxModule module) {
        try {
            module.clearBulkCache();
            return true;
        } catch (IllegalStateException | UncheckedIOException deviceFailure) {
            return false;
        }
    }

    private static double readVoltage(VoltageSensor sensor) {
        try {
            return sensor.getVoltage();
        } catch (IllegalStateException | UncheckedIOException deviceFailure) {
            return Double.NaN;
        }
    }

    /** Returns whether the most recent cache configuration or clear succeeded on all tracked hubs. */
    public boolean isBulkCacheHealthy() {
        return controlCacheHealthy && expansionCacheHealthy;
    }

    /** Returns whether the most recent battery voltage attempt supplied a finite positive reading. */
    public boolean isVoltageHealthy() {
        return voltageHealthy;
    }

    /** Returns the smoothing time of the battery voltage in seconds. */
    public double getVoltageEmaTauSec() {
        return voltageEmaTauSec;
    }

    /** Returns the last battery voltage exactly as it was measured, in volts. */
    public double getLatestRawBatteryVoltage() {
        return latestRawBatteryVoltage;
    }

    /** Returns the smoothed battery voltage in volts. Use this one for decisions. */
    public double getLatestBatteryVoltage() {
        return latestBatteryVoltage;
    }

    /**
     * Returns true if the servos get their power from a Servo Power Injector and not from the
     * hub.
     */
    public boolean hasExternalServoPowerInjector() {
        return hasExternalServoPowerInjector;
    }

    /** Tells the manager whether the servos get their power from a Servo Power Injector. */
    public void setHasExternalServoPowerInjector(boolean hasExternalServoPowerInjector) {
        this.hasExternalServoPowerInjector = hasExternalServoPowerInjector;
    }

    /** Returns how many hubs were found. */
    public int getAllHubCount() {
        return allHubCount;
    }

    /** Returns how many Expansion Hubs were found. */
    public int getExpansionHubCount() {
        return expansionHubCount;
    }

    /**
     * Returns how many times the stored values of the Control Hub were cleared so that they are
     * read again.
     */
    public long getControlHubClearCount() {
        return controlHubClearCount;
    }

    /**
     * Returns how many times the stored values of the Expansion Hubs were cleared so that they
     * are read again.
     */
    public long getExpansionHubClearCount() {
        return expansionHubClearCount;
    }

    /**
     * Returns how many loops did not need new values from the Expansion Hubs, which saved time.
     */
    public long getExpansionHubSkipCount() {
        return expansionHubSkipCount;
    }
}
