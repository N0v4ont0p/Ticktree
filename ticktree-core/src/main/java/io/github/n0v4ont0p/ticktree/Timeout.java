package io.github.n0v4ont0p.ticktree;

/**
 * Passes the child's status through until {@code durationNanos} elapses from this activation's
 * onEnter (measured via the injected {@link TimeSource}); on the first tick where elapsed exceeds
 * the duration, halts the child and returns FAILURE — even if the child would have returned RUNNING
 * that tick (PLAN.md §6.3).
 */
public final class Timeout extends Decorator {

    private final long durationNanos;
    private final TimeSource clock;
    private long startNanos;   // set in onEnter

    public Timeout(long durationNanos, TimeSource clock, Node child) {
        super("timeout", child);
        if (clock == null) throw new IllegalArgumentException("timeout requires a TimeSource");
        this.durationNanos = durationNanos;
        this.clock = clock;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        startNanos = clock.nowNanos();
    }

    @Override
    protected Status doTick(Blackboard bb) {
        if (clock.nowNanos() - startNanos > durationNanos) {
            child.halt(bb);        // stop the (possibly still-running) child on expiry
            return Status.FAILURE;
        }
        return child.tick(bb);
    }
}
