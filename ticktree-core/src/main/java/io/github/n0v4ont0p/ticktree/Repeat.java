package io.github.n0v4ont0p.ticktree;

/**
 * Runs the child {@code times} times; RUNNING while iterating; SUCCESS after that many successes; a
 * child FAILURE aborts to FAILURE (PLAN.md §6.3).
 *
 * <p>On each child SUCCESS we return RUNNING so the NEXT decorator tick calls {@code child.tick}
 * again — AbstractNode then re-enters the child (fresh onEnter) automatically. This is the OPPOSITE
 * of Parallel: repeat WANTS the restart, so it must NOT suppress re-ticking a terminal child. One
 * child tick per decorator tick also means repeat can never busy-loop within a single tick.
 */
public final class Repeat extends Decorator {

    private final int times;
    private int completed = 0;   // successes so far; reset in onEnter

    public Repeat(int times, Node child) {
        super("repeat", child);
        if (times < 1) throw new IllegalArgumentException("repeat times must be >= 1");
        this.times = times;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        completed = 0;
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        if (s == Status.RUNNING) return Status.RUNNING;
        if (s == Status.FAILURE) return Status.FAILURE;
        completed++;   // SUCCESS
        return completed >= times ? Status.SUCCESS : Status.RUNNING;
    }
}
