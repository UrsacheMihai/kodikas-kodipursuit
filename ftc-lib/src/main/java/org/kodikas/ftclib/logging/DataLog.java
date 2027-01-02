package org.kodikas.ftclib.logging;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Records chosen values in memory while the robot runs and writes them to a CSV file afterwards.
 *
 * <p>All memory is reserved when a column is added, so {@link #record(double)} allocates
 * {@code 0 bytes/tick}. When the memory is full, the oldest rows are replaced. The file is written
 * by a background thread, first under a temporary name, and gets its real name when it is complete.</p>
 *
 * <p>One object records one run. All methods except the writing itself belong to the thread that
 * runs the robot loop.</p>
 */
public final class DataLog {

    /** A folder on the robot controller that a computer can read over USB or Wi-Fi. */
    public static final File ROBOT_FOLDER = new File("/sdcard/FIRST/pursuit-logs");

    /** Time between two rows unless the constructor gets another value: 0.05 s, 20 rows per second. */
    public static final double DEFAULT_SECONDS_PER_ROW = 0.05;

    /** Number of rows unless the constructor gets another value: 4 minutes at 20 rows per second. */
    public static final int DEFAULT_MAX_ROWS = 4800;

    /** How many files with the same name stay in the folder. */
    public static final int KEPT_FILES = 20;

    private static final String TIME_COLUMN = "time_s";
    private static final String FILE_SUFFIX = ".csv";
    private static final String TEMP_SUFFIX = ".tmp";
    private static final long DECIMALS = 10_000L;
    private static final double LARGEST_FIXED_POINT = 1.0e12;
    private static final Object FILE_LOCK = new Object();

    private final String name;
    private final double secondsPerRow;
    private final int maxRows;
    private final double[] times;
    private final List<Column> columns = new ArrayList<>();

    private int nextRow;
    private int rowCount;
    private double timeSec;
    private double sinceRowSec;
    private double lastRowSec;
    private boolean saved;
    private volatile String saveProblem;

    private static final class Column {
        final String name;
        final DoubleSupplier number;
        final BooleanSupplier flag;
        final Supplier<String> text;
        final double[] numbers;
        final String[] texts;

        Column(String name, DoubleSupplier number, BooleanSupplier flag, Supplier<String> text, int rows) {
            this.name = name;
            this.number = number;
            this.flag = flag;
            this.text = text;
            this.numbers = text == null ? new double[rows] : null;
            this.texts = text == null ? null : new String[rows];
        }

        void read(int row) {
            if (text != null) {
                texts[row] = null;
                texts[row] = text.get();
            } else {
                numbers[row] = Double.NaN;
                numbers[row] = number != null ? number.getAsDouble() : flag.getAsBoolean() ? 1.0 : 0.0;
            }
        }
    }

    /**
     * Creates a log with 20 rows per second that keeps the last 4 minutes.
     *
     * @param name start of the file name: letters, digits, {@code -} and {@code _}
     * @throws IllegalArgumentException if the name has other characters or is empty
     */
    public DataLog(String name) {
        this(name, DEFAULT_SECONDS_PER_ROW, DEFAULT_MAX_ROWS);
    }

    /**
     * Creates a log with your own speed and length.
     *
     * @param name          start of the file name: letters, digits, {@code -} and {@code _}
     * @param secondsPerRow time between two rows in seconds; 0 records a row in every loop
     * @param maxRows       number of rows to keep; when they are full, the oldest are replaced
     * @throws IllegalArgumentException if a value cannot be used
     */
    public DataLog(String name, double secondsPerRow, int maxRows) {
        if (name == null || !name.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Use only letters, digits, - and _ in the log name: " + name);
        }
        if (!(secondsPerRow >= 0.0) || Double.isInfinite(secondsPerRow)) {
            throw new IllegalArgumentException("secondsPerRow must be 0 or more: " + secondsPerRow);
        }
        if (maxRows < 1) {
            throw new IllegalArgumentException("maxRows must be 1 or more: " + maxRows);
        }
        this.name = name;
        this.secondsPerRow = secondsPerRow;
        this.maxRows = maxRows;
        this.times = new double[maxRows];
        this.sinceRowSec = secondsPerRow;
        this.lastRowSec = Double.NEGATIVE_INFINITY;
    }

    /**
     * Adds a column with numbers. The file keeps 4 digits after the point.
     *
     * @param column title of the column; put the unit in it, for example {@code speed_mps}
     * @param value  where to read the number, for example {@code () -> pose.x}
     * @return this log
     * @throws IllegalArgumentException if the title is empty or already used, or the value is {@code null}
     * @throws IllegalStateException    if the first row was already recorded
     */
    public DataLog addNumber(String column, DoubleSupplier value) {
        return add(column, value, value, null, null);
    }

    /**
     * Adds a column for something that is true or false. The file shows 1 or 0.
     *
     * @param column title of the column
     * @param value  where to read it, for example {@code () -> gamepad1.a}
     * @return this log
     * @throws IllegalArgumentException if the title is empty or already used, or the value is {@code null}
     * @throws IllegalStateException    if the first row was already recorded
     */
    public DataLog addFlag(String column, BooleanSupplier value) {
        return add(column, value, null, value, null);
    }

    /**
     * Adds a column with words, such as the name of a state. Return a text that already exists;
     * putting a new text together in every loop creates garbage. Commas, quotation marks and line
     * breaks become spaces in the file.
     *
     * @param column title of the column
     * @param value  where to read the text, for example {@code () -> state.name()}
     * @return this log
     * @throws IllegalArgumentException if the title is empty or already used, or the value is {@code null}
     * @throws IllegalStateException    if the first row was already recorded
     */
    public DataLog addText(String column, Supplier<String> value) {
        return add(column, value, null, null, value);
    }

    private DataLog add(String column, Object source, DoubleSupplier number, BooleanSupplier flag,
            Supplier<String> text) {
        if (rowCount > 0 || saved) {
            throw new IllegalStateException("Add all columns before the first record: " + column);
        }
        if (source == null) {
            throw new IllegalArgumentException("The column has no value to read: " + column);
        }
        String title = column == null ? "" : clean(column).trim();
        boolean used = title.equals(TIME_COLUMN);
        for (Column other : columns) {
            used |= other.name.equals(title);
        }
        if (title.isEmpty() || used) {
            throw new IllegalArgumentException("The column title is empty or already used: " + column);
        }
        columns.add(new Column(title, number, flag, text, maxRows));
        return this;
    }

    /**
     * Reads all columns if it is time for the next row. Call it once in every loop.
     * If a value cannot be read because its code throws an exception, that cell stays empty and the
     * robot goes on. After {@link #save(File)} it does nothing.
     *
     * @param dtSeconds time since the last loop in seconds. In a KodiOpMode use {@code getLastElapsedSeconds()}, so that
     *                  slow loops count in full
     */
    public void record(double dtSeconds) {
        if (saved) {
            return;
        }
        if (Double.isFinite(dtSeconds) && dtSeconds > 0.0) {
            timeSec += dtSeconds;
            sinceRowSec += dtSeconds;
        }
        if (sinceRowSec < secondsPerRow || timeSec - lastRowSec < 0.5 * secondsPerRow) {
            return;
        }
        lastRowSec = timeSec;
        sinceRowSec = Math.min(sinceRowSec - secondsPerRow, secondsPerRow);
        times[nextRow] = timeSec;
        for (int i = 0; i < columns.size(); i++) {
            try {
                columns.get(i).read(nextRow);
            } catch (RuntimeException ignored) {
                // Column.read has already emptied the cell.
            }
        }
        nextRow = (nextRow + 1) % maxRows;
        rowCount = Math.min(maxRows, rowCount + 1);
    }

    /**
     * Returns how many rows are in memory.
     *
     * @return number of rows, at most {@code maxRows}
     */
    public int getRowCount() {
        return rowCount;
    }

    /**
     * Ends the recording and writes the file in the background, so STOP is not delayed. The new file
     * gets the next free number, for example {@code teleop_7.csv} after {@code teleop_6.csv}. Of the
     * files with this name, only the newest 20 stay. This method never throws an
     * exception because of the folder.
     *
     * @param folder where to write; it is created if it is missing. On the robot use {@link #ROBOT_FOLDER}
     * @return the writing thread, so a test can wait for it with {@code join()}, or {@code null} if
     *         there is nothing to write: no rows, no folder or already saved
     */
    public Thread save(File folder) {
        if (saved || rowCount == 0 || folder == null) {
            return null;
        }
        saved = true;
        Thread writer = new Thread(() -> write(folder), "DataLogWriter");
        writer.setDaemon(true);
        writer.start();
        return writer;
    }

    /**
     * Says why the file could not be written.
     *
     * @return the reason, or {@code null} if there was no problem so far
     */
    public String getSaveProblem() {
        return saveProblem;
    }

    private void write(File folder) {
        synchronized (FILE_LOCK) {
            File temp = new File(folder, name + TEMP_SUFFIX);
            try {
                if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
                    throw new IOException("Cannot create the folder " + folder);
                }
                try (FileOutputStream out = new FileOutputStream(temp);
                     Writer writer = new BufferedWriter(
                             new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
                    writeRows(writer);
                    writer.flush();
                    out.getFD().sync();
                }
                int number = newestNumber(folder) + 1;
                File file = new File(folder, name + "_" + number + FILE_SUFFIX);
                if (file.exists() || !temp.renameTo(file)) {
                    throw new IOException("Cannot create the file " + file);
                }
                deleteOld(folder, number - KEPT_FILES);
            } catch (IOException | RuntimeException failure) {
                saveProblem = failure.toString();
                temp.delete();
            }
        }
    }

    private int newestNumber(File folder) throws IOException {
        int newest = 0;
        String[] files = folder.list();
        if (files == null) {
            throw new IOException("Cannot read the folder " + folder);
        }
        for (String file : files) {
            newest = Math.max(newest, numberOf(file));
        }
        return newest;
    }

    private void deleteOld(File folder, int newestToDelete) {
        String[] files = folder.list();
        if (files == null) {
            return;
        }
        for (String file : files) {
            int number = numberOf(file);
            if (number > 0 && number <= newestToDelete) {
                new File(folder, file).delete();
            }
        }
    }

    /** The number in a file name of this log, or 0 for every other file. */
    private int numberOf(String file) {
        String start = name + "_";
        if (!file.startsWith(start) || !file.endsWith(FILE_SUFFIX)
                || file.length() <= start.length() + FILE_SUFFIX.length()) {
            return 0;
        }
        String digits = file.substring(start.length(), file.length() - FILE_SUFFIX.length());
        return digits.matches("[1-9][0-9]{0,7}") ? Integer.parseInt(digits) : 0;
    }

    private void writeRows(Writer writer) throws IOException {
        StringBuilder line = new StringBuilder(TIME_COLUMN);
        for (Column column : columns) {
            line.append(',').append(column.name);
        }
        writer.append(line.append('\n'));
        int first = rowCount < maxRows ? 0 : nextRow;
        for (int i = 0; i < rowCount; i++) {
            int row = (first + i) % maxRows;
            line.setLength(0);
            appendNumber(line, times[row]);
            for (Column column : columns) {
                line.append(',');
                if (column.texts == null) {
                    appendNumber(line, column.numbers[row]);
                } else if (column.texts[row] != null) {
                    line.append(clean(column.texts[row]));
                }
            }
            writer.append(line.append('\n'));
        }
    }

    private static String clean(String text) {
        return text.replace(',', ' ').replace(';', ' ').replace('\t', ' ')
                .replace('"', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static void appendNumber(StringBuilder line, double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return;
        }
        if (Math.abs(value) >= LARGEST_FIXED_POINT) {
            line.append(value);
            return;
        }
        long scaled = Math.round(value * DECIMALS);
        if (scaled < 0) {
            line.append('-');
            scaled = -scaled;
        }
        line.append(scaled / DECIMALS);
        long rest = scaled % DECIMALS;
        if (rest != 0) {
            line.append('.');
            for (long unit = DECIMALS / 10; rest != 0; unit /= 10) {
                line.append((char) ('0' + rest / unit));
                rest %= unit;
            }
        }
    }
}
