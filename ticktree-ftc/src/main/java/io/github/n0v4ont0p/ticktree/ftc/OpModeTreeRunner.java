package io.github.n0v4ont0p.ticktree.ftc;

import java.util.function.BooleanSupplier;

import io.github.n0v4ont0p.ticktree.BehaviorTree;

/**
 * Drives a {@link BehaviorTree} from an OpMode's lifecycle (PLAN.md §7.4, §9.3). This is a
 * <b>composition</b> helper a team calls from its OWN OpMode/LinearOpMode — TickTree does not
 * provide a base class to extend (it sits above what you already have, §4).
 *
 * <h3>LinearOpMode</h3>
 * Call {@link #runLinear} from {@code runOpMode()} after {@code waitForStart()}:
 * <pre>{@code
 *   waitForStart();
 *   OpModeTreeRunner.runLinear(tree, this::opModeIsActive);
 * }</pre>
 * It ticks until {@code keepRunning} is false or the thread is interrupted, and <b>halts the tree on
 * ANY exit</b> (the {@code finally}), so actuators stop when the OpMode ends for any reason. It does
 * <b>not swallow {@link InterruptedException}</b> (§7.4): if the thread is interrupted it throws IE
 * (after halting), which propagates out to your {@code runOpMode()} (also declared to throw IE).
 *
 * <h3>Iterative OpMode</h3>
 * There is no hook the library can install for the iterative lifecycle — the SDK calls <i>your</i>
 * {@code stop()}, which TickTree cannot intercept. So the pattern is explicit and just uses
 * {@link BehaviorTree}'s own zero-arg methods:
 * <pre>{@code
 *   @Override public void loop() { tree.tick(); }
 *   @Override public void stop() { tree.halt(); }   // YOU must halt here — this is the actuator-stop guarantee
 * }</pre>
 * (No wrapper is provided for this because it would only forward to {@code tick()}/{@code halt()}.)
 */
public final class OpModeTreeRunner {

    private OpModeTreeRunner() {}

    /**
     * Tick {@code tree} until {@code keepRunning} returns false or the current thread is interrupted;
     * halt the tree on any exit. Throws {@link InterruptedException} on interruption (never swallows it).
     *
     * @param keepRunning typically {@code opMode::opModeIsActive}
     */
    public static void runLinear(BehaviorTree tree, BooleanSupplier keepRunning) throws InterruptedException {
        if (tree == null) throw new IllegalArgumentException("tree must not be null");
        if (keepRunning == null) throw new IllegalArgumentException("keepRunning must not be null");
        try {
            while (keepRunning.getAsBoolean()) {
                if (Thread.interrupted()) {                       // honors + clears the interrupt flag
                    throw new InterruptedException("OpMode thread interrupted");
                }
                tree.tick();
            }
        } finally {
            tree.halt();   // actuators stop on ANY exit: keepRunning false, InterruptedException, or other throwable
        }
    }
}
