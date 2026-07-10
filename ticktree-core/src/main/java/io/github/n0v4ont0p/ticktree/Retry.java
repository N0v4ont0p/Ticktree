package io.github.n0v4ont0p.ticktree;

/**
 * Re-runs the child up to {@code times} attempts on FAILURE; a SUCCESS short-circuits to SUCCESS;
 * exhausting all attempts returns FAILURE (PLAN.md §6.3). Like {@link Repeat}, it re-enters the
 * child via normal {@code tick()} re-invocation (no terminal-suppression).
 */
public final class Retry extends Decorator {

    private final int times;
    private int attempts = 0;   // failures so far; reset in onEnter

    public Retry(int times, Node child) {
        super("retry", child);
        if (times < 1) throw new IllegalArgumentException("retry times must be >= 1");
        this.times = times;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        attempts = 0;
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        if (s == Status.RUNNING) return Status.RUNNING;
        if (s == Status.SUCCESS) return Status.SUCCESS;
        attempts++;   // FAILURE
        return attempts >= times ? Status.FAILURE : Status.RUNNING;
    }
}
