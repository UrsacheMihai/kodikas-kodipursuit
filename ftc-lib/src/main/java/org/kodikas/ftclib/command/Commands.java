package org.kodikas.ftclib.command;

import java.util.function.BooleanSupplier;

/**
 * Static factory for pre-allocated composite and primitive {@link Command} instances.
 *
 * <p>All returned command objects pre-allocate their internal state arrays at construction time
 * (during OpMode {@code init()}) and reset primitive counters in {@link Command#init()},
 * guaranteeing strictly {@code 0 bytes/tick} heap allocation during {@link Command#init()},
 * {@link Command#execute(double)}, {@link Command#isFinished()}, and {@link Command#end(boolean)}.</p>
 */
public final class Commands {

    private Commands() {
    }

    /**
     * Creates a sequential command group that executes each step in order, advancing immediately
     * when a step's {@link Command#isFinished()} returns {@code true}.
     *
     * @param commands pre-allocated child commands
     * @return pre-allocated sequential composite command
     */
    public static Command sequence(Command... commands) {
        return new SequentialCommandGroup(commands);
    }

    /**
     * Creates a parallel command group that executes all child commands concurrently until
     * <i>every</i> child command has finished.
     *
     * @param commands pre-allocated child commands
     * @return pre-allocated parallel-all composite command
     */
    public static Command parallel(Command... commands) {
        return new ParallelCommandGroup(commands);
    }

    /**
     * Creates a parallel race command group that executes all child commands concurrently until
     * <i>any one</i> child command finishes, immediately interrupting the remaining active children.
     *
     * @param commands pre-allocated child commands
     * @return pre-allocated parallel-race composite command
     */
    public static Command race(Command... commands) {
        return new ParallelRaceCommandGroup(commands);
    }

    /**
     * Creates a zero-allocation event gate command that remains active until {@code condition}
     * evaluates to {@code true}.
     *
     * @param condition boolean predicate polled on every tick
     * @return pre-allocated wait-until command
     */
    public static Command waitUntil(BooleanSupplier condition) {
        return waitUntil(condition, 0);
    }

    /**
     * Creates a zero-allocation event gate command claiming {@code requirementsMask} until
     * {@code condition} evaluates to {@code true}.
     *
     * @param condition        boolean predicate polled on every tick
     * @param requirementsMask subsystem requirement bitmask
     * @return pre-allocated wait-until command
     */
    public static Command waitUntil(BooleanSupplier condition, int requirementsMask) {
        return new WaitUntilCommand(condition, requirementsMask);
    }

    /**
     * Creates an instant command that invokes {@code action} once during {@link Command#init()}
     * and finishes immediately on the same tick.
     *
     * @param action runnable action to invoke
     * @return pre-allocated instant command
     */
    public static Command runOnce(Runnable action) {
        return runOnce(action, 0);
    }

    /**
     * Creates an instant command claiming {@code requirementsMask} that invokes {@code action}
     * once during {@link Command#init()} and finishes immediately.
     *
     * @param action           runnable action to invoke
     * @param requirementsMask subsystem requirement bitmask
     * @return pre-allocated instant command
     */
    public static Command runOnce(Runnable action, int requirementsMask) {
        return new InstantCommand(action, requirementsMask);
    }

    /**
     * Creates a continuous command claiming {@code requirementsMask} that invokes {@code action}
     * on every {@link Command#execute(double)} tick until interrupted.
     *
     * @param action           runnable action to invoke every tick
     * @param requirementsMask subsystem requirement bitmask
     * @return pre-allocated continuous command
     */
    public static Command run(Runnable action, int requirementsMask) {
        return new ContinuousCommand(action, requirementsMask);
    }

    /**
     * Creates a no-op command with no subsystem requirements that never finishes naturally.
     *
     * @return pre-allocated idle command
     */
    public static Command idle() {
        return idle(0);
    }

    /**
     * Creates a no-op command claiming {@code requirementsMask} that holds subsystem ownership
     * until preempted.
     *
     * @param requirementsMask subsystem requirement bitmask
     * @return pre-allocated idle command
     */
    public static Command idle(int requirementsMask) {
        return new IdleCommand(requirementsMask);
    }

    // A child that starts its own group again while the group ends: every old child ends first.
    private static Throwable startAgainAfter(Command group, boolean startAgain, Throwable failure) {
        if (startAgain) {
            try {
                group.init();
            } catch (RuntimeException | Error broken) {
                return KodiScheduler.join(failure, broken);
            }
        }
        return failure;
    }

    private static void rejectShared(int mask, Command command, String group) {
        int shared = mask & command.requirementsMask();
        if (shared != 0) {
            throw new IllegalArgumentException("Two commands of this " + group + " group need the same subsystem, number "
                    + Integer.numberOfTrailingZeros(shared));
        }
    }

    private static final class SequentialCommandGroup implements Command {
        private final Command[] steps;
        private final int combinedMask;
        private int currentIndex;
        private boolean stepRunning;
        private int run;

        SequentialCommandGroup(Command[] commands) {
            if (commands == null) {
                this.steps = new Command[0];
                this.combinedMask = 0;
                return;
            }
            this.steps = new Command[commands.length];
            int mask = 0;
            for (int i = 0; i < commands.length; i++) {
                this.steps[i] = commands[i];
                if (commands[i] != null) {
                    mask |= commands[i].requirementsMask();
                }
            }
            this.combinedMask = mask;
        }

        @Override
        public void init() {
            run++;
            startFrom(0);
        }

        private void startFrom(int index) {
            currentIndex = index;
            while (currentIndex < steps.length && steps[currentIndex] == null) {
                currentIndex++;
            }
            stepRunning = currentIndex < steps.length;
            if (stepRunning) {
                steps[currentIndex].init();
            }
        }

        // A step may schedule a command that ends this group. Then nothing more is done here.
        @Override
        public void execute(double dtSeconds) {
            if (!stepRunning) {
                return;
            }
            int thisRun = run;
            Command current = steps[currentIndex];
            current.execute(dtSeconds);
            if (run != thisRun || !current.isFinished() || run != thisRun) {
                return;
            }
            stepRunning = false;
            current.end(false);
            if (run == thisRun) {
                startFrom(currentIndex + 1);
            }
        }

        @Override
        public boolean isFinished() {
            return currentIndex >= steps.length;
        }

        @Override
        public void end(boolean interrupted) {
            run++;
            int index = currentIndex;
            boolean endStep = interrupted && stepRunning;
            stepRunning = false;
            currentIndex = steps.length;
            if (endStep) {
                steps[index].end(true);
            }
        }

        @Override
        public int requirementsMask() {
            return combinedMask;
        }
    }

    private static final class ParallelCommandGroup implements Command {
        private final Command[] children;
        private final boolean[] running;
        private final int combinedMask;
        private int run;
        private boolean ending;
        private boolean startAgain;

        ParallelCommandGroup(Command[] commands) {
            if (commands == null) {
                this.children = new Command[0];
                this.running = new boolean[0];
                this.combinedMask = 0;
                return;
            }
            this.children = new Command[commands.length];
            this.running = new boolean[commands.length];
            int mask = 0;
            for (int i = 0; i < commands.length; i++) {
                this.children[i] = commands[i];
                if (commands[i] != null) {
                    rejectShared(mask, commands[i], "parallel");
                    mask |= commands[i].requirementsMask();
                }
            }
            this.combinedMask = mask;
        }

        @Override
        public void init() {
            if (ending) {
                startAgain = true;
                return;
            }
            int thisRun = ++run;
            for (int i = 0; i < children.length; i++) {
                running[i] = false;
            }
            for (int i = 0; i < children.length && run == thisRun; i++) {
                if (children[i] != null) {
                    running[i] = true;
                    children[i].init();
                }
            }
        }

        // A child may schedule a command that ends this group. Then nothing more is done here.
        @Override
        public void execute(double dtSeconds) {
            int thisRun = run;
            for (int i = 0; i < children.length && run == thisRun; i++) {
                if (!running[i]) {
                    continue;
                }
                Command child = children[i];
                child.execute(dtSeconds);
                if (run == thisRun && child.isFinished() && run == thisRun) {
                    running[i] = false;
                    child.end(false);
                }
            }
        }

        @Override
        public boolean isFinished() {
            for (int i = 0; i < running.length; i++) {
                if (running[i]) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void end(boolean interrupted) {
            startAgain = false;
            if (ending) {
                return;
            }
            run++;
            if (interrupted) {
                Throwable failure = null;
                ending = true;
                for (int i = 0; i < children.length; i++) {
                    if (running[i] && children[i] != null) {
                        running[i] = false;
                        try {
                            children[i].end(true);
                        } catch (RuntimeException | Error broken) {
                            failure = KodiScheduler.join(failure, broken);
                        }
                    }
                }
                ending = false;
                failure = startAgainAfter(this, startAgain, failure);
                KodiScheduler.rethrow(failure);
            }
        }

        @Override
        public int requirementsMask() {
            return combinedMask;
        }
    }

    private static final class ParallelRaceCommandGroup implements Command {
        private final Command[] children;
        private final int combinedMask;
        private boolean finished;
        private int winnerIndex;
        private int started;
        private int run;
        private boolean ending;
        private boolean startAgain;

        ParallelRaceCommandGroup(Command[] commands) {
            if (commands == null) {
                this.children = new Command[0];
                this.combinedMask = 0;
                return;
            }
            this.children = new Command[commands.length];
            int mask = 0;
            for (int i = 0; i < commands.length; i++) {
                this.children[i] = commands[i];
                if (commands[i] != null) {
                    rejectShared(mask, commands[i], "race");
                    mask |= commands[i].requirementsMask();
                }
            }
            this.combinedMask = mask;
        }

        @Override
        public void init() {
            if (ending) {
                startAgain = true;
                return;
            }
            finished = true;
            for (Command child : children) {
                finished &= child == null;
            }
            winnerIndex = -1;
            started = 0;
            int thisRun = ++run;
            for (int i = 0; i < children.length && run == thisRun; i++) {
                started = i + 1;
                if (children[i] != null) {
                    children[i].init();
                }
            }
        }

        @Override
        public void execute(double dtSeconds) {
            if (finished) {
                return;
            }
            int thisRun = run;
            for (int i = 0; i < children.length; i++) {
                Command child = children[i];
                if (child == null) {
                    continue;
                }
                child.execute(dtSeconds);
                if (run != thisRun) {
                    return;
                }
                boolean childFinished = child.isFinished();
                if (run != thisRun) {
                    return;
                }
                if (childFinished) {
                    finished = true;
                    winnerIndex = i;
                    return;
                }
            }
        }

        @Override
        public boolean isFinished() {
            return finished;
        }

        @Override
        public void end(boolean interrupted) {
            startAgain = false;
            if (ending) {
                return;
            }
            run++;
            finished = true;
            int count = started;
            started = 0;
            Throwable failure = null;
            ending = true;
            for (int i = 0; i < count; i++) {
                Command child = children[i];
                if (child == null) {
                    continue;
                }
                try {
                    child.end(interrupted || i != winnerIndex);
                } catch (RuntimeException | Error broken) {
                    failure = KodiScheduler.join(failure, broken);
                }
            }
            ending = false;
            failure = startAgainAfter(this, startAgain, failure);
            KodiScheduler.rethrow(failure);
        }

        @Override
        public int requirementsMask() {
            return combinedMask;
        }
    }

    private static final class WaitUntilCommand implements Command {
        private final BooleanSupplier condition;
        private final int mask;

        WaitUntilCommand(BooleanSupplier condition, int mask) {
            if (condition == null) {
                throw new IllegalArgumentException("Condition must not be null");
            }
            this.condition = condition;
            this.mask = mask;
        }

        @Override
        public boolean isFinished() {
            return condition.getAsBoolean();
        }

        @Override
        public int requirementsMask() {
            return mask;
        }
    }

    private static final class InstantCommand implements Command {
        private final Runnable action;
        private final int mask;

        InstantCommand(Runnable action, int mask) {
            if (action == null) {
                throw new IllegalArgumentException("Action must not be null");
            }
            this.action = action;
            this.mask = mask;
        }

        @Override
        public void init() {
            action.run();
        }

        @Override
        public boolean isFinished() {
            return true;
        }

        @Override
        public int requirementsMask() {
            return mask;
        }
    }

    private static final class ContinuousCommand implements Command {
        private final Runnable action;
        private final int mask;

        ContinuousCommand(Runnable action, int mask) {
            if (action == null) {
                throw new IllegalArgumentException("Action must not be null");
            }
            this.action = action;
            this.mask = mask;
        }

        @Override
        public void execute(double dtSeconds) {
            action.run();
        }

        @Override
        public boolean isFinished() {
            return false;
        }

        @Override
        public int requirementsMask() {
            return mask;
        }
    }

    private static final class IdleCommand implements Command {
        private final int mask;

        IdleCommand(int mask) {
            this.mask = mask;
        }

        @Override
        public boolean isFinished() {
            return false;
        }

        @Override
        public int requirementsMask() {
            return mask;
        }
    }
}
