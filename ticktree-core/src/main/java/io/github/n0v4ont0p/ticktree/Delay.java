package io.github.n0v4ont0p.ticktree;

/**
 * Returns RUNNING without ticking the child at all until {@code durationNanos} elapses from
 * onEnter, then ticks the child normally from then on (PLAN.md §6.3).
 */
public final class Delay extends Decorator {

    private final long durationNanos;
    private final TimeSource clock;
    private long startNanos;   // set in onEnter

    public Delay(long durationNanos, TimeSource clock, Node child) {
        super("delay", child);
        if (clock == null) throw new IllegalArgumentException("delay requires a TimeSource");
        this.durationNanos = durationNanos;
        this.clock = clock;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        startNanos = clock.nowNanos();
    }

    @Override
    protected Status doTick(Blackboard bb) {
        if (clock.nowNanos() - startNanos < durationNanos) {
            return Status.RUNNING;   // still waiting — child not ticked yet
        }
        return child.tick(bb);
    }
}
