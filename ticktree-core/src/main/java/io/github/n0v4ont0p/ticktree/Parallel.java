package io.github.n0v4ont0p.ticktree;

import java.util.Arrays;

/**
 * Parallel — ticks all children each tick (not short-circuit) and arbitrates on two independent
 * thresholds (PLAN.md §6.2). {@code successPolicy}/{@code failurePolicy} are each REQUIRE_ALL or
 * REQUIRE_ONE, giving the full 2×2 matrix. On whichever threshold is met, every still-RUNNING
 * child is halted before Parallel returns its terminal status.
 *
 * <p><b>Terminal-child tracking (the subtle part, and the Round 5 interaction):</b> once a child
 * has returned SUCCESS/FAILURE during THIS Parallel activation, Parallel must not tick it again —
 * {@link AbstractNode#tick} treats any call after a terminal return as a fresh activation (it would
 * re-run {@code onEnter} and restart the child). So Parallel records each child's terminal status
 * in {@link #childResult} (null = still running), reset in {@code onEnter}, and each tick only ticks
 * children whose entry is still null. This is Parallel's own per-activation bookkeeping about
 * <i>which children to tick</i> — it never calls anything but tick()/halt() on a child, so the
 * dumb-driver rule holds.
 */
public final class Parallel extends Composite {

    public enum Policy { REQUIRE_ALL, REQUIRE_ONE }

    private final Policy successPolicy;
    private final Policy failurePolicy;
    private final Status[] childResult;   // per-child terminal status; null while still running

    public Parallel(Policy successPolicy, Policy failurePolicy, Node... children) {
        super("parallel", children);
        if (successPolicy == null || failurePolicy == null) {
            throw new IllegalArgumentException("parallel policies must not be null");
        }
        this.successPolicy = successPolicy;
        this.failurePolicy = failurePolicy;
        this.childResult = new Status[children.length];   // build-time alloc; reused every tick
    }

    /** All must succeed; abort (FAILURE) as soon as any child fails. */
    public static Parallel all(Node... children) {
        return new Parallel(Policy.REQUIRE_ALL, Policy.REQUIRE_ONE, children);
    }

    /** First child to finish decides the outcome (a race). */
    public static Parallel race(Node... children) {
        return new Parallel(Policy.REQUIRE_ONE, Policy.REQUIRE_ONE, children);
    }

    @Override
    protected void onEnter(Blackboard bb) {
        Arrays.fill(childResult, null);   // fresh activation — no children terminal yet (no alloc)
    }

    @Override
    protected final Status doTick(Blackboard bb) {
        int success = 0, failure = 0;
        for (int i = 0; i < children.length; i++) {
            if (childResult[i] == null) {                 // still running → tick it
                Status s = children[i].tick(bb);
                if (s != Status.RUNNING) {
                    childResult[i] = s;                   // now terminal — never tick again this activation
                }
            }
            if (childResult[i] == Status.SUCCESS) success++;
            else if (childResult[i] == Status.FAILURE) failure++;
        }

        int n = children.length;
        boolean successMet = (successPolicy == Policy.REQUIRE_ALL) ? success == n : success >= 1;
        boolean failureMet = (failurePolicy == Policy.REQUIRE_ALL) ? failure == n : failure >= 1;

        // Success takes precedence if both thresholds are crossed in the same tick.
        if (successMet) { haltRunning(bb); return Status.SUCCESS; }
        if (failureMet) { haltRunning(bb); return Status.FAILURE; }
        return Status.RUNNING;
    }

    @Override
    protected void doHalt(Blackboard bb) {
        haltRunning(bb);
    }

    /** Halt every child that has not yet gone terminal (each such child is RUNNING → halted once). */
    private void haltRunning(Blackboard bb) {
        for (int i = 0; i < children.length; i++) {
            if (childResult[i] == null) {
                children[i].halt(bb);
            }
        }
    }
}
