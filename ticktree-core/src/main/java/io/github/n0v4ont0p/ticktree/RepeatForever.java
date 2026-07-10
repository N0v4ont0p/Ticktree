package io.github.n0v4ont0p.ticktree;

/**
 * Re-runs the child indefinitely; only a child FAILURE (or an external halt) exits (PLAN.md §6.3).
 * A child SUCCESS just restarts it (return RUNNING → next tick re-enters the child).
 */
public final class RepeatForever extends Decorator {
    public RepeatForever(Node child) {
        super("repeatForever", child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        return s == Status.FAILURE ? Status.FAILURE : Status.RUNNING;
    }
}
