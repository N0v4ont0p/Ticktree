package io.github.n0v4ont0p.ticktree.ftc;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.StatefulAction;
import io.github.n0v4ont0p.ticktree.Status;

/**
 * Shared lifecycle for the FTCLib/SolversLib command shims (PLAN.md §9.2). Deliberately references
 * <b>neither</b> concrete {@code Command} type — only {@code java.util.function} views of the four
 * lifecycle methods — so {@link FtcLibCommandAction} and {@link SolversLibCommandAction} each depend
 * only on their own library, and a team using one never triggers class-loading of the other (so the
 * other library need not be on the classpath).
 *
 * <p>Lifecycle mapping (from a Command's initialize/execute/isFinished/end):
 * <ul>
 *   <li>{@code onStart}  → {@code command.initialize()}</li>
 *   <li>{@code onRunning}→ {@code command.execute()}; when {@code isFinished()} first observes true,
 *       {@code command.end(false)} is called that same tick, then SUCCESS is returned</li>
 *   <li>{@code onHalt}   → {@code command.end(true)} (the preemption-safety line)</li>
 * </ul>
 * {@code end(...)} is called <b>at most once per activation</b> with the correct {@code interrupted}
 * flag — a halted command gets exactly one {@code end(true)}, a completed one exactly one
 * {@code end(false)}, never both.
 *
 * <p><b>FAILURE semantics (decision — §9.2 gap):</b> a Command has no native failure signal (only
 * {@code isFinished()} + {@code end(interrupted)}), so this shim is structurally <b>RUNNING/SUCCESS
 * only</b>: {@code onRunning} never returns FAILURE. Express a "failed" command through tree
 * STRUCTURE instead — wrap it in a {@code Timeout} (a command that never finishes → FAILURE, and the
 * timeout halts it via {@code end(true)}), or gate it with a {@code Guard}/{@code Condition}.
 * Inventing a failure signal in the adapter would mean guessing a policy that belongs in the tree.
 *
 * <p><b>⚠ Known limitation — no subsystem mutual-exclusion.</b> This adapter does NOT consult
 * {@code Command.getRequirements()} and provides no resource arbitration. If the same Command (or
 * two commands touching the same hardware) is ALSO scheduled via FTCLib/SolversLib's
 * {@code CommandScheduler} elsewhere on the robot, or wrapped in more than one TickTree leaf,
 * nothing here prevents both paths from driving the same actuator at once. <b>Do not mix scheduling
 * paradigms for one subsystem:</b> drive a given subsystem <i>entirely</i> through
 * {@code CommandScheduler} OR <i>entirely</i> through TickTree, never both. Within TickTree, express
 * mutual exclusion through tree structure (e.g. a {@code Selector}).
 */
public abstract class CommandAction implements StatefulAction {

    private final Runnable initialize;
    private final Runnable execute;
    private final BooleanSupplier isFinished;
    private final Consumer<Boolean> end;   // accept(false)/accept(true) box to the cached Boolean — no alloc
    private boolean ended;

    protected CommandAction(Runnable initialize, Runnable execute, BooleanSupplier isFinished, Consumer<Boolean> end) {
        this.initialize = require(initialize, "initialize");
        this.execute = require(execute, "execute");
        this.isFinished = require(isFinished, "isFinished");
        this.end = require(end, "end");
    }

    @Override
    public final void onStart(Blackboard bb) {
        ended = false;
        initialize.run();
    }

    @Override
    public final Status onRunning(Blackboard bb) {
        execute.run();
        if (isFinished.getAsBoolean()) {
            endOnce(false);          // natural completion: end(false) NOW, before returning SUCCESS
            return Status.SUCCESS;
        }
        return Status.RUNNING;
    }

    @Override
    public final void onHalt(Blackboard bb) {
        endOnce(true);               // preemption: end(true)
    }

    private void endOnce(boolean interrupted) {
        if (!ended) {
            ended = true;
            end.accept(interrupted);
        }
    }

    /** Type-agnostic null check (references no Command type) — used by subclasses before super(). */
    protected static <T> T require(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
        return value;
    }
}
