package org.kodikas.ftclib.logging;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DataLogTest {

    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    private double number;
    private boolean flag;
    private String text;

    private DataLog fullLog(double secondsPerRow, int maxRows) {
        return new DataLog("run", secondsPerRow, maxRows)
                .addNumber("speed_mps", () -> number)
                .addFlag("shooting", () -> flag)
                .addText("state", () -> text);
    }

    @Test
    public void theFileHoldsWhatTheRobotHadInEveryRow() throws Exception {
        DataLog log = fullLog(0.0, 10);
        number = -1.25;
        text = "DRIVE";
        log.record(0.02);
        number = 0.00004;
        flag = true;
        text = "a,b\"c\r\nd";
        log.record(0.02);
        number = Double.NaN;
        text = null;
        log.record(0.02);
        number = 12.34567;
        log.record(0.02);
        number = 2.5e13;
        log.record(0.02);
        number = Double.NEGATIVE_INFINITY;
        log.record(0.02);
        assertEquals(6, log.getRowCount());
        assertEquals(Arrays.asList(
                "time_s,speed_mps,shooting,state",
                "0.02,-1.25,0,DRIVE",
                "0.04,0,1,a b c  d",
                "0.06,,1,",
                "0.08,12.3457,1,",
                "0.1,2.5E13,1,",
                "0.12,,1,"), saved(log, "run_1.csv"));
        assertNull(log.getSaveProblem());
    }

    @Test
    public void smallFractionsKeepTheirZeros() throws Exception {
        DataLog log = new DataLog("digits", 0.0, 9).addNumber("a,b", () -> number);
        rejected(() -> log.addNumber("a b", () -> 0.0));
        for (double value : new double[] {1.0005, -0.0001, 1.05, 0.99996, -3.0}) {
            number = value;
            log.record(1.0);
        }
        assertEquals(Arrays.asList("time_s,a b", "1,1.0005", "2,-0.0001", "3,1.05", "4,1", "5,-3"),
                saved(log, "digits_1.csv"));
    }

    @Test
    public void rowsComeAtTheChosenSpeedWhateverTheLoopDoes() throws Exception {
        for (double dt : new double[] {0.004, 0.011, 0.02, 0.05}) {
            DataLog log = new DataLog("speed_" + Math.round(dt * 1000));
            for (double t = 0.0; t < 10.0; t += dt) {
                log.record(dt);
            }
            assertEquals("loop " + dt, 200, log.getRowCount(), 2);
        }
        DataLog slow = new DataLog("slow");
        for (int i = 0; i < 10; i++) {
            slow.record(0.2);
        }
        assertEquals(10, slow.getRowCount());
        slow.record(3.0);
        for (int i = 0; i < 10; i++) {
            slow.record(0.001);
        }
        assertEquals("a long pause gives no burst of rows", 11, slow.getRowCount());
    }

    @Test
    public void badLoopTimesDoNotBreakTheClock() throws Exception {
        DataLog log = new DataLog("clock", 0.0, 10);
        for (double dt : new double[] {0.02, Double.NaN, -5.0, Double.POSITIVE_INFINITY, 0.0, 0.02}) {
            log.record(dt);
        }
        assertEquals(Arrays.asList("time_s", "0.02", "0.02", "0.02", "0.02", "0.02", "0.04"),
                saved(log, "clock_1.csv"));
    }

    @Test
    public void aFullLogKeepsTheNewestRowsInOrder() throws Exception {
        DataLog log = new DataLog("full", 0.0, 3).addNumber("n", () -> number)
                .addFlag("even", () -> number % 2 == 0).addText("word", () -> text);
        for (int i = 1; i <= 8; i++) {
            number = i;
            text = "w" + i;
            log.record(1.0);
        }
        assertEquals(3, log.getRowCount());
        assertEquals(Arrays.asList("time_s,n,even,word", "6,6,1,w6", "7,7,0,w7", "8,8,1,w8"), saved(log, "full_1.csv"));
    }

    @Test
    public void aValueThatCannotBeReadLeavesOnlyItsOwnCellEmpty() throws Exception {
        DataLog log = new DataLog("broken", 0.0, 1)
                .addNumber("length", () -> text.length())
                .addText("upper", () -> text.trim())
                .addFlag("long", () -> text.length() > 2)
                .addNumber("ok", () -> 7.0);
        text = "abc";
        log.record(1.0);
        text = null;
        log.record(1.0);
        assertEquals("an old value must not stay in the replaced row",
                Arrays.asList("time_s,length,upper,long,ok", "2,,,,7"), saved(log, "broken_1.csv"));
    }

    @Test
    public void aTitleNeverLooksLikeMoreColumns() throws Exception {
        DataLog log = new DataLog("marks", 0.0, 5).addNumber("pose (x;y;\th)", () -> 1.0);
        log.record(1.0);
        assertEquals(Arrays.asList("time_s,pose (x y  h)", "1,1"), saved(log, "marks_1.csv"));
    }

    @Test
    public void everyRunGetsTheNextNumberAndOnlyOldFilesOfThisLogGo() throws Exception {
        File folder = temp.newFolder();
        List<String> others = Arrays.asList("run_1.txt", "run_red_1.csv", "run_1_2.csv", "run_.csv",
                "run_01.csv", "notes.csv", "other_1.csv");
        for (String other : others) {
            assertTrue(new File(folder, other).createNewFile());
        }
        for (int i = 1; i <= DataLog.KEPT_FILES + 3; i++) {
            DataLog log = new DataLog("run").addNumber("n", () -> number);
            number = i;
            log.record(1.0);
            log.save(folder).join();
            assertNull(log.getSaveProblem());
        }
        List<String> expected = new ArrayList<>(others);
        for (int i = 4; i <= DataLog.KEPT_FILES + 3; i++) {
            expected.add("run_" + i + ".csv");
            assertEquals(Arrays.asList("time_s,n", "1," + i), read(new File(folder, "run_" + i + ".csv")));
        }
        String[] found = folder.list();
        Arrays.sort(found);
        expected.sort(null);
        assertArrayEquals(expected.toArray(), found);
    }

    @Test
    public void savingEndsTheRecordingAndHappensOnce() throws Exception {
        File folder = new File(temp.newFolder(), "new/folder");
        DataLog log = new DataLog("run");
        assertNull("no rows", log.save(folder));
        assertFalse(folder.exists());
        log.record(0.02);
        assertNull("no folder", log.save(null));
        Thread writer = log.save(folder);
        assertTrue(writer.isDaemon());
        log.record(1.0);
        assertNull(log.save(folder));
        writer.join();
        assertEquals(1, log.getRowCount());
        assertArrayEquals(new String[] {"run_1.csv"}, folder.list());
    }

    @Test
    public void aFolderThatCannotBeUsedIsReportedAndHarmless() throws Exception {
        File file = temp.newFile();
        DataLog log = new DataLog("run");
        log.record(0.02);
        log.save(file).join();
        assertNotNull(log.getSaveProblem());
        assertTrue(file.isFile());
    }

    @Test
    public void twoLogsSavedTogetherBothGetAFile() throws Exception {
        File folder = temp.newFolder();
        List<Thread> writers = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            DataLog log = new DataLog("run");
            log.record(0.02);
            writers.add(log.save(folder));
        }
        for (Thread writer : writers) {
            writer.join();
        }
        assertEquals(8, folder.list().length);
    }

    @Test
    public void mistakesAreReportedDuringInit() {
        for (String bad : new String[] {null, "", "a b", "../a", "a/b", "a.b"}) {
            rejected(() -> new DataLog(bad));
        }
        rejected(() -> new DataLog("run", -0.1, 10));
        rejected(() -> new DataLog("run", Double.NaN, 10));
        rejected(() -> new DataLog("run", Double.POSITIVE_INFINITY, 10));
        rejected(() -> new DataLog("run", 0.05, 0));
        DataLog log = new DataLog("run").addNumber("x", () -> 0.0);
        rejected(() -> log.addFlag("x", () -> true));
        rejected(() -> log.addText("time_s", () -> ""));
        rejected(() -> log.addNumber(" ", () -> 0.0));
        rejected(() -> log.addNumber(null, () -> 0.0));
        rejected(() -> log.addNumber("y", null));
        log.record(0.02);
        try {
            log.addNumber("late", () -> 0.0);
            fail("a column after the first row");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("late"));
        }
    }

    @Test
    public void recordingCreatesNoGarbage() throws Exception {
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        Object id = Thread.currentThread().getId();
        DataLog log = fullLog(0.0, 100);
        text = "DRIVE";
        long least = Long.MAX_VALUE;
        for (int round = 0; round < 10; round++) {
            long before = (Long) allocated.invoke(bean, id);
            for (int i = 0; i < 10_000; i++) {
                number = i;
                log.record(0.02);
            }
            least = Math.min(least, (Long) allocated.invoke(bean, id) - before);
        }
        assertTrue(least + " bytes in 10000 loops", least < 1_000);
    }

    private static void rejected(Runnable mistake) {
        try {
            mistake.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        fail("not rejected");
    }

    @Test
    public void aFolderThatCannotBeReadKeepsTheOldRuns() throws Exception {
        File folder = temp.newFolder();
        assertTrue(new File(folder, "run_1.csv").createNewFile());
        File unreadable = new File(folder.getPath()) {
            @Override
            public String[] list() {
                return null;
            }
        };
        DataLog log = fullLog(0.0, 10);
        log.record(0.02);
        log.save(unreadable).join();
        assertNotNull(log.getSaveProblem());
        assertEquals(0L, new File(folder, "run_1.csv").length());
    }

    private List<String> saved(DataLog log, String name) throws Exception {
        File folder = temp.newFolder();
        log.save(folder).join();
        assertArrayEquals(new String[] {name}, folder.list());
        return read(new File(folder, name));
    }

    private static List<String> read(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                lines.add(line);
            }
        }
        return lines;
    }
}
