package org.kodikas.ftclib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;
import org.kodikas.ftclib.ballistics.BallisticProfile;
import org.kodikas.ftclib.ballistics.ShotSolution;
import org.kodikas.ftclib.ballistics.SotmSolver;
import org.kodikas.ftclib.command.Command;
import org.kodikas.ftclib.command.Commands;
import org.kodikas.ftclib.command.KodiScheduler;
import org.kodikas.ftclib.command.Subsystem;
import org.kodikas.ftclib.command.Trigger;
import org.kodikas.ftclib.hardware.CachedMotor;
import org.kodikas.ftclib.hardware.KodiOpMode;
import org.kodikas.ftclib.hardware.LynxHubManager;
import org.kodikas.ftclib.hardware.MotorShutdown;
import org.kodikas.ftclib.hardware.PowerBudgeter;
import org.kodikas.ftclib.pursuit.KodiPathChain;
import org.kodikas.ftclib.pursuit.PursuitFollower;
import org.kodikas.ftclib.pursuit.PathConstraints;
import org.kodikas.ftclib.localization.PoseEstimator;
import org.kodikas.ftclib.math.ChassisSpeeds;
import org.kodikas.ftclib.math.Pose2d;
import org.kodikas.ftclib.math.Vec2d;

/**
 * Holds code examples of the pages in {@code ftc-lib/docs}. The examples compile and run here, and the
 * last test compares every page with them and with {@link DocLessonsTest}, {@link DocReferenceTest}
 * and {@link DocWorkshopTest}.
 */
public class DocExamplesTest {

    private static final File SOURCE =
            new File("src/test/java/org/kodikas/ftclib/DocExamplesTest.java");
    private static final File LESSONS =
            new File("src/test/java/org/kodikas/ftclib/DocLessonsTest.java");
    private static final File REFERENCE =
            new File("src/test/java/org/kodikas/ftclib/DocReferenceTest.java");
    private static final File WORKSHOP =
            new File("src/test/java/org/kodikas/ftclib/DocWorkshopTest.java");
    private static final File PAGES = new File("docs/pages");
    private static final File CLASSES = new File("docs/api");

    // doc:begin subsystem
    static final class Arm implements Subsystem {
        static final int ID = 0;
        private final CachedMotor motor;
        private double wantedPower;
        private double dt;

        Arm(CachedMotor motor) {
            this.motor = motor;
        }

        @Override
        public int subsystemId() {
            return ID;
        }

        void setPower(double power) {
            wantedPower = power;
        }

        @Override
        public void compute(double dtSeconds) {
            dt = dtSeconds;
            motor.setTargetPower(wantedPower);
        }

        @Override
        public void writeActuators() {
            motor.flush(dt);
        }

        void stop() {
            MotorShutdown.stopAll(motor);
        }
    }
    // doc:end

    // doc:begin command
    static final class RunArmFor implements Command {
        private final Arm arm;
        private final double seconds;
        private double elapsed;

        RunArmFor(Arm arm, double seconds) {
            this.arm = arm;
            this.seconds = seconds;
        }

        @Override
        public int requirementsMask() {
            return arm.requirementMask();
        }

        @Override
        public void init() {
            elapsed = 0.0;
        }

        @Override
        public void execute(double dtSeconds) {
            elapsed += dtSeconds;
            arm.setPower(0.5);
        }

        @Override
        public boolean isFinished() {
            return elapsed >= seconds;
        }

        @Override
        public void end(boolean interrupted) {
            arm.setPower(0.0);
        }
    }
    // doc:end

    // doc:begin opmode
    abstract static class ArmTeleOp extends KodiOpMode {
        private LynxHubManager hubs;
        private PowerBudgeter power;
        private Arm arm;
        private Trigger button;

        @Override
        protected void onInit() {
            hubs = new LynxHubManager(hardwareMap, false);
            power = new PowerBudgeter(false);
            CachedMotor motor = new CachedMotor(
                    hardwareMap.get(DcMotorEx.class, "armMotor"),
                    PowerBudgeter.PriorityTier.AUXILIARY,
                    power,
                    PowerBudgeter.DEFAULT_MAX_SLEW_PER_SEC);
            arm = new Arm(motor);

            KodiScheduler scheduler = getScheduler();
            scheduler.setBulkCacheHook(hubs::clearBulkCaches);
            scheduler.setPowerBudgetHook(dt -> power.update(hubs));
            scheduler.registerSubsystem(arm);
            button = scheduler.registerTrigger(new Trigger())
                    .whileTrue(new RunArmFor(arm, 1.5));
        }

        @Override
        protected void onLoop(double dtSeconds) {
            button.setState(gamepad1.a);
        }

        @Override
        protected void onStop() {
            if (arm != null) {
                arm.stop();
            }
        }
    }
    // doc:end

    @Test
    public void commandsRunOnTheScheduler() {
        Arm arm = new Arm(new CachedMotor(
                null, PowerBudgeter.PriorityTier.AUXILIARY, null, 0.0));
        // doc:begin compose
        KodiScheduler scheduler = new KodiScheduler();
        scheduler.registerSubsystem(arm);
        boolean[] sensor = {false};

        Command routine = Commands.sequence(
                new RunArmFor(arm, 0.10),
                Commands.waitUntil(() -> sensor[0]),
                Commands.runOnce(() -> arm.setPower(1.0), arm.requirementMask()));
        scheduler.schedule(routine);
        // doc:end
        for (int i = 0; i < 5; i++) {
            scheduler.tick(0.01);
        }
        assertEquals(0.5, arm.motor.getLastAppliedPower(), 0.0);
        for (int i = 0; i < 20; i++) {
            scheduler.tick(0.01);
        }
        assertEquals(0.0, arm.motor.getLastAppliedPower(), 0.0);
        assertTrue(scheduler.isScheduled(routine));
        sensor[0] = true;
        scheduler.tick(0.01);
        scheduler.tick(0.01);
        assertFalse(scheduler.isScheduled(routine));
        assertEquals(1.0, arm.motor.getLastAppliedPower(), 0.0);
    }

    @Test
    public void buttonsStartAndStopCommands() {
        int[] taps = {0};
        Command tap = Commands.runOnce(() -> taps[0]++);
        Command hold = Commands.idle();
        KodiScheduler scheduler = new KodiScheduler();
        // doc:begin trigger
        Trigger button = scheduler.registerTrigger(new Trigger())
                .onTap(tap, 0.25)
                .whileHeldAfter(hold, 0.25);

        button.setState(true);
        scheduler.tick(0.02);
        // doc:end
        button.setState(false);
        scheduler.tick(0.02);
        assertEquals(1, taps[0]);
        button.setState(true);
        for (int i = 0; i < 20; i++) {
            scheduler.tick(0.02);
        }
        assertTrue(scheduler.isScheduled(hold));
        button.setState(false);
        scheduler.tick(0.02);
        assertFalse(scheduler.isScheduled(hold));
        assertEquals(1, taps[0]);
    }

    @Test
    public void aPathIsBuiltFollowedAndMirrored() {
        // doc:begin path
        PathConstraints limits = new PathConstraints();
        limits.maxVelMPerS = 1.2;

        KodiPathChain red = KodiPathChain.builder(Pose2d.of(0.30, 0.60, 0.0))
                .withConstraints(limits)
                .lineTo(Vec2d.of(1.00, 0.60))
                .withConstantHeading(0.0)
                .withEndVelocity(0.5)
                .hermiteQuinticTo(Vec2d.of(1.60, 1.40), Vec2d.of(0.6, 0.0), Vec2d.of(0.0, 0.6))
                .withLinearHeading(Math.toRadians(90.0))
                .build();

        KodiPathChain blue = red.mirrorForAlliance(
                KodiPathChain.Alliance.BLUE, KodiPathChain.FieldSymmetry.ROTATIONAL_180, 3.6576);
        // doc:end
        assertEquals(3.6576 - 0.30, blue.getStartPose().x, 1.0e-9);
        assertEquals(Math.PI, Math.abs(blue.getStartPose().heading), 1.0e-9);

        Pose2d pose = new Pose2d().copyFrom(red.getStartPose());
        ChassisSpeeds measured = new ChassisSpeeds();
        double dt = 0.01;
        // doc:begin follow
        PursuitFollower follower = new PursuitFollower();
        ChassisSpeeds wanted = new ChassisSpeeds();
        follower.start(red);
        while (!follower.isFinished()) {
            follower.update(pose, measured, dt, wanted);
            driveRobot(wanted, measured, pose, dt);
        }
        // doc:end
        assertEquals(1.60, pose.x, 0.05);
        assertEquals(1.40, pose.y, 0.05);
        assertEquals(Math.toRadians(90.0), pose.heading, 0.06);
    }

    private double drivenSec;

    private void driveRobot(ChassisSpeeds wanted, ChassisSpeeds measured, Pose2d pose, double dt) {
        measured.copyFrom(wanted);
        ChassisSpeeds field = new ChassisSpeeds();
        wanted.robotToFieldInto(pose.heading, field);
        pose.set(pose.x + field.vx * dt, pose.y + field.vy * dt, pose.heading + wanted.omega * dt);
        drivenSec += dt;
        assertTrue("the path did not end", drivenSec < 10.0);
    }

    @Test
    public void theShotIsSolvedFromATable() {
        // doc:begin shot
        BallisticProfile table = new BallisticProfile(
                new double[] {1.0, 2.0, 3.0},     // distance, meters
                new double[] {0.20, 0.45, 0.70},  // hood servo, 0 to 1
                new double[] {0.25, 0.42, 0.60},  // flight time, seconds
                new double[] {0.60, 0.70, 0.80}); // flywheel power, 0 to 1
        SotmSolver solver = new SotmSolver(table, 0.05, 0.0);
        ShotSolution shot = new ShotSolution();

        Pose2d robot = Pose2d.of(0.5, 1.0, 0.0);
        ChassisSpeeds fieldSpeed = new ChassisSpeeds();
        Vec2d target = Vec2d.of(2.55, 1.0);
        solver.solve(robot, fieldSpeed, target, 1, false, false, true, shot);
        // doc:end
        assertEquals(2.0, shot.virtualDistanceMeters, 1.0e-6);
        assertEquals(0.45, shot.hoodPitchNormalized, 1.0e-6);
        assertEquals(0.0, shot.turretYawRad, 1.0e-6);
    }

    @Test
    public void twoWheelsGiveSpeedAndSpin() {
        // doc:begin spinwheels
        double wheelDiameter = 0.096; // meters
        double ballSpeed = 6.0;       // meters per second
        double topspin = 0.40;        // 0.40 is 40% topspin, -0.40 is 40% backspin

        double upperSurface = ballSpeed * (1.0 + topspin); // 8.4 m/s
        double lowerSurface = ballSpeed * (1.0 - topspin); // 3.6 m/s

        double perTurn = Math.PI * wheelDiameter;          // meters
        double upperRpm = 60.0 * upperSurface / perTurn;
        double lowerRpm = 60.0 * lowerSurface / perTurn;
        // doc:end
        assertEquals(8.4, upperSurface, 1.0e-9);
        assertEquals(3.6, lowerSurface, 1.0e-9);
        assertEquals(ballSpeed, (upperSurface + lowerSurface) / 2.0, 1.0e-9);
        assertEquals(topspin, (upperSurface - lowerSurface) / (upperSurface + lowerSurface), 1.0e-9);
        assertEquals(1671.1, upperRpm, 0.1);
        assertEquals(716.2, lowerRpm, 0.1);
    }

    @Test
    public void thePositionComesFromOdometry() {
        // doc:begin pose
        PoseEstimator estimator = new PoseEstimator(Pose2d.of(0.3, 0.6, 0.0));
        Pose2d pose = new Pose2d();

        boolean accepted = estimator.updateOdometry(
                0.31, 0.60, 0.0,  // odometry x, y (meters), heading (radians)
                1.0, 0.0, 0.0,    // robot speed: forward, left (m/s), turning (rad/s)
                0.01);            // seconds since the last update
        estimator.getEstimatedPoseInto(pose);
        // doc:end
        assertTrue(accepted);
        assertEquals(0.31, pose.x, 1.0e-9);
        assertFalse(estimator.updateOdometry(9.0, 0.6, 0.0, 1.0, 0.0, 0.0, 0.01));
    }

    @Test
    public void mathWritesIntoExistingObjects() {
        // doc:begin math
        Pose2d robot = Pose2d.of(1.0, 2.0, Math.toRadians(90.0));
        Vec2d cameraOnRobot = Vec2d.of(0.20, 0.05); // 20 cm forward, 5 cm left
        Vec2d cameraOnField = new Vec2d();
        robot.transformLocalToFieldInto(cameraOnRobot, cameraOnField);
        // cameraOnField is now (0.95, 2.20)
        // doc:end
        assertEquals(0.95, cameraOnField.x, 1.0e-9);
        assertEquals(2.20, cameraOnField.y, 1.0e-9);
    }

    @Test
    public void thePagesShowExactlyTheseExamples() throws IOException {
        assertTrue("run from the module folder", new File("build.gradle").isFile());
        // The pages are not in Git, so a fresh copy of the project has no docs folder.
        File[] found = PAGES.listFiles((folder, name) -> name.endsWith(".html"));
        if (found == null) {
            return;
        }
        List<File> pages = new ArrayList<>(Arrays.asList(found));
        pages.add(new File("docs/index.html"));
        File[] classes = CLASSES.listFiles((folder, name) -> name.endsWith(".html"));
        assertTrue("docs/api is missing", classes != null);
        pages.addAll(Arrays.asList(classes));
        for (String folder : new String[] {"docs/ro/pages", "docs/ro/api"}) {
            File[] romanian = new File(folder).listFiles((dir, name) -> name.endsWith(".html"));
            assertTrue(folder + " is missing", romanian != null && romanian.length > 0);
            pages.addAll(Arrays.asList(romanian));
        }
        String source = read(SOURCE) + read(LESSONS) + read(REFERENCE) + read(WORKSHOP);
        Set<String> shownNames = new TreeSet<>();
        Set<String> shownCode = new TreeSet<>();
        Set<String> copiedCode = new TreeSet<>();
        for (File page : pages) {
            String html = read(page);
            Matcher file = Pattern.compile("data-file=\"([^\"]*)\"").matcher(html);
            while (file.find()) {
                String[] parts = plain(file.group(1)).split("\n\n", 3);
                assertTrue(parts[0].startsWith("package ") && parts[1].startsWith("import "));
                copiedCode.add(parts[2].trim());
            }
            Matcher example = Pattern.compile(
                    "<code data-example=\"(\\w+)\">(.*?)</code>", Pattern.DOTALL).matcher(html);
            while (example.find()) {
                String shown = plain(example.group(2).replaceAll("</?[ia]\\b[^>]*>", "")).trim();
                assertEquals(page.getName() + " " + example.group(1),
                        inItsOwnFile(cut(source, example.group(1))), shown);
                shownCode.add(shown);
                shownNames.add(example.group(1));
            }
        }
        Set<String> allNames = new TreeSet<>();
        Matcher name = Pattern.compile("// doc:begin (\\w+)\n").matcher(source);
        while (name.find()) {
            allNames.add(name.group(1));
        }
        assertEquals(allNames, shownNames);
        assertFalse(copiedCode.isEmpty());
        assertTrue("Copy whole file gives other code", shownCode.containsAll(copiedCode));
    }

    private static String plain(String html) {
        return html.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&amp;", "&");
    }

    /** The start of a class as a reader needs it. Here every example is a nested class. */
    private static String inItsOwnFile(String code) {
        return code
                .replaceFirst("^abstract static class (\\w*Auto)\\b",
                        "@Autonomous(name = \"$1\")\npublic class $1")
                .replaceFirst("^abstract static class (\\w+)",
                        "@TeleOp(name = \"$1\")\npublic class $1")
                .replaceFirst("^static final class", "public final class")
                .replaceFirst("(?m)^public static class", "public class");
    }

    private static String cut(String source, String name) {
        String begin = "// doc:begin " + name + "\n";
        int from = source.indexOf(begin);
        assertTrue("no example " + name, from >= 0);
        String[] lines = source.substring(from + begin.length(), source.indexOf("// doc:end", from))
                .split("\n");
        int indent = lines[0].length() - lines[0].trim().length();
        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            text.append(line.length() > indent ? line.substring(indent) : line.trim()).append('\n');
        }
        return text.toString().trim();
    }

    private static String read(File file) throws IOException {
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            while (line != null) {
                text.append(line).append('\n');
                line = reader.readLine();
            }
        }
        return text.toString();
    }
}
