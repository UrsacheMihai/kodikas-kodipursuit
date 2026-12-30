package org.kodikas.ftclib;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Automated architectural boundary audit verifying the Pure-JVM Isolation Law (Q1),
 * Android API-25 NIO.2 file API prohibition, and Season-Agnostic Module Quarantine Law (STRAT-41).
 */
public class PureJvmBoundaryAuditTest {

    private static final String HARDWARE_PATH_SEGMENT = "/org/kodikas/ftclib/hardware/";
    private static final String FORBIDDEN_NIO_FILE_TOKEN = "java." + "nio.file";

    private static final String[] FORBIDDEN_SDK_TOKENS = new String[] {
        "com.qualcomm.",
        "org.firstinspires.",
        "android."
    };

    private static final String[] FORBIDDEN_SEASON_TOKENS = new String[] {
        "teamcode",
        "biobuzz",
        "pollen",
        "flower",
        "nectar",
        "hive",
        "plow",
        "seesaw"
    };

    private File locateFtcLibJavaRoot(String relativeFromModule, String relativeFromRepo) {
        File direct = new File(relativeFromModule);
        if (direct.isDirectory()) {
            return direct;
        }
        File fromRepoRoot = new File(relativeFromRepo);
        if (fromRepoRoot.isDirectory()) {
            return fromRepoRoot;
        }
        fail("Could not locate " + relativeFromRepo + " from working dir: "
                + new File(".").getAbsolutePath());
        return direct;
    }

    private void collectJavaFiles(File dir, List<File> outFiles) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (int i = 0; i < children.length; i++) {
            File f = children[i];
            if (f.isDirectory()) {
                collectJavaFiles(f, outFiles);
            } else if (f.getName().endsWith(".java")) {
                outFiles.add(f);
            }
        }
    }

    private static String readUtf8File(File file) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        FileInputStream in = new FileInputStream(file);
        try {
            int n;
            while ((n = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
            }
        } finally {
            in.close();
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    @Test
    public void testPureJvmPackagesContainZeroSdkOrAndroidImports() throws IOException {
        File mainRoot = locateFtcLibJavaRoot("src/main/java", "ftc-lib/src/main/java");
        List<File> allMainFiles = new ArrayList<File>();
        collectJavaFiles(mainRoot, allMainFiles);
        assertFalse("ftc-lib/src/main/java must contain .java files", allMainFiles.isEmpty());

        int pureJvmFileCount = 0;
        int hardwareFileCount = 0;

        for (int i = 0; i < allMainFiles.size(); i++) {
            File file = allMainFiles.get(i);
            String normalizedPath = file.getPath().replace('\\', '/');
            String source = readUtf8File(file);
            String lowerSource = source.toLowerCase();

            assertFalse(
                    "API-25 violation in " + normalizedPath
                            + ": forbidden reference to '" + FORBIDDEN_NIO_FILE_TOKEN + "'",
                    source.contains(FORBIDDEN_NIO_FILE_TOKEN));

            for (int s = 0; s < FORBIDDEN_SEASON_TOKENS.length; s++) {
                String forbiddenSeason = FORBIDDEN_SEASON_TOKENS[s];
                assertFalse(
                        "Season-isolation violation in " + normalizedPath
                                + ": forbidden reference to '" + forbiddenSeason + "'",
                        lowerSource.contains(forbiddenSeason));
            }

            if (normalizedPath.contains(HARDWARE_PATH_SEGMENT)) {
                hardwareFileCount++;
                continue;
            }

            for (int t = 0; t < FORBIDDEN_SDK_TOKENS.length; t++) {
                String forbidden = FORBIDDEN_SDK_TOKENS[t];
                assertFalse(
                        "Pure-JVM violation in " + normalizedPath
                                + ": forbidden reference to '" + forbidden + "'",
                        source.contains(forbidden));
            }
            pureJvmFileCount++;
        }

        assertTrue("Expected at least 20 pure-JVM source files in :ftc-lib, found " + pureJvmFileCount,
                pureJvmFileCount >= 20);
        assertTrue("Expected at least 1 hardware source file in :ftc-lib, found " + hardwareFileCount,
                hardwareFileCount >= 1);
    }

    @Test
    public void testHardwarePackageIsDecoupledFromTeamCode() throws IOException {
        File hardwareDir = locateFtcLibJavaRoot(
                "src/main/java/org/kodikas/ftclib/hardware",
                "ftc-lib/src/main/java/org/kodikas/ftclib/hardware");
        assertTrue("Expected hardware package directory to exist", hardwareDir.isDirectory());

        List<File> javaFiles = new ArrayList<File>();
        collectJavaFiles(hardwareDir, javaFiles);
        assertFalse("Hardware package must contain .java files", javaFiles.isEmpty());

        for (int i = 0; i < javaFiles.size(); i++) {
            File file = javaFiles.get(i);
            String source = readUtf8File(file);
            String lowerSource = source.toLowerCase();
            assertFalse(
                    "API-25 violation in hardware/" + file.getName()
                            + ": forbidden reference to '" + FORBIDDEN_NIO_FILE_TOKEN + "'",
                    source.contains(FORBIDDEN_NIO_FILE_TOKEN));
            for (int s = 0; s < FORBIDDEN_SEASON_TOKENS.length; s++) {
                String forbiddenSeason = FORBIDDEN_SEASON_TOKENS[s];
                assertFalse(
                        "Season-isolation violation in hardware/" + file.getName()
                                + ": forbidden reference to '" + forbiddenSeason + "'",
                        lowerSource.contains(forbiddenSeason));
            }
        }
    }

    @Test
    public void testFtcLibTestsContainZeroJavaNioFileReferences() throws IOException {
        File testRoot = locateFtcLibJavaRoot("src/test/java", "ftc-lib/src/test/java");
        List<File> testFiles = new ArrayList<File>();
        collectJavaFiles(testRoot, testFiles);
        assertFalse("ftc-lib/src/test/java must contain .java files", testFiles.isEmpty());

        for (int i = 0; i < testFiles.size(); i++) {
            File file = testFiles.get(i);
            String source = readUtf8File(file);
            assertFalse(
                    file.getPath() + " must not reference '" + FORBIDDEN_NIO_FILE_TOKEN + "'",
                    source.contains(FORBIDDEN_NIO_FILE_TOKEN));
        }
    }
}
