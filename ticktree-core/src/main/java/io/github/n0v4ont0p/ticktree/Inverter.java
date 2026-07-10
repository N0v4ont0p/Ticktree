package io.github.n0v4ont0p.ticktree;

/** Inverts the child's terminal status (SUCCESS↔FAILURE); RUNNING passes through (PLAN.md §6.3). */
public final class Inverter extends Decorator {
    public Inverter(Node child) {
        super("inverter", child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        if (s == Status.RUNNING) return Status.RUNNING;
        return s == Status.SUCCESS ? Status.FAILURE : Status.SUCCESS;
    }
}
